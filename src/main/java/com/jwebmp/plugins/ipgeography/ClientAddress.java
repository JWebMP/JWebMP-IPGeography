package com.jwebmp.plugins.ipgeography;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Optional;

/**
 * Works out which client address is worth a lookup. Only literal IP addresses are accepted, nothing is ever resolved
 * through DNS, and addresses that cannot have a location (loopback, private, link-local, carrier-grade NAT,
 * documentation, multicast, reserved, unspecified) are rejected.
 */
public final class ClientAddress
{
	private ClientAddress()
	{
	}

	/**
	 * Resolves the address to look up for a request.
	 *
	 * @param remoteHost       the transport peer address
	 * @param forwardedFor     the raw {@code X-Forwarded-For} value(s) joined with commas, or {@code null}
	 * @param trustedProxyHops how many trusted proxies append to the header; 0 ignores the header entirely
	 * @return the public address, or empty when there is nothing to look up
	 */
	public static Optional<String> resolve(String remoteHost, String forwardedFor, int trustedProxyHops)
	{
		String candidate = remoteHost;
		if (trustedProxyHops > 0 && forwardedFor != null && !forwardedFor.isBlank())
		{
			String[] entries = forwardedFor.split(",");
			if (entries.length < trustedProxyHops)
			{
				// fewer hops than trusted proxies: the header did not come through the expected chain
				return Optional.empty();
			}
			candidate = entries[entries.length - trustedProxyHops];
		}
		return publicAddress(candidate);
	}

	/**
	 * Validates one address as written in a header or taken from a socket.
	 *
	 * @param text the address, optionally with a port or in brackets
	 * @return the address text to look up, or empty when it is malformed or not a public address
	 */
	public static Optional<String> publicAddress(String text)
	{
		return parse(text).filter(ClientAddress::isPublic)
		                  .map(ClientAddress::toText);
	}

	static String toText(InetAddress address)
	{
		if (address instanceof java.net.Inet4Address)
		{
			return address.getHostAddress();
		}
		// RFC 5952 text: lower case, no leading zeros, longest run of zero groups (two or more) as "::"
		byte[] b = address.getAddress();
		int[] groups = new int[8];
		for (int i = 0; i < 8; i++)
		{
			groups[i] = ((b[2 * i] & 0xff) << 8) | (b[2 * i + 1] & 0xff);
		}
		int bestStart = -1;
		int bestLength = 0;
		for (int i = 0; i < 8; )
		{
			if (groups[i] != 0)
			{
				i++;
				continue;
			}
			int start = i;
			while (i < 8 && groups[i] == 0)
			{
				i++;
			}
			if (i - start > bestLength)
			{
				bestStart = start;
				bestLength = i - start;
			}
		}
		if (bestLength < 2)
		{
			bestStart = -1;
		}
		StringBuilder text = new StringBuilder();
		for (int i = 0; i < 8; i++)
		{
			if (i == bestStart)
			{
				text.append("::");
				i += bestLength - 1;
				continue;
			}
			if (text.length() > 0 && text.charAt(text.length() - 1) != ':')
			{
				text.append(':');
			}
			text.append(Integer.toHexString(groups[i]));
		}
		return text.toString();
	}

	static Optional<InetAddress> parse(String text)
	{
		if (text == null)
		{
			return Optional.empty();
		}
		String value = text.trim();
		if (value.isEmpty() || value.length() > 64)
		{
			return Optional.empty();
		}
		if (value.startsWith("["))
		{
			int close = value.indexOf(']');
			if (close < 0)
			{
				return Optional.empty();
			}
			String rest = value.substring(close + 1);
			if (!rest.isEmpty() && !rest.matches(":\\d{1,5}"))
			{
				return Optional.empty();
			}
			value = value.substring(1, close);
		}
		else if (value.indexOf(':') > 0 && value.indexOf(':') == value.lastIndexOf(':') && value.indexOf('.') > 0)
		{
			// IPv4 with a port
			String port = value.substring(value.indexOf(':') + 1);
			if (!port.matches("\\d{1,5}"))
			{
				return Optional.empty();
			}
			value = value.substring(0, value.indexOf(':'));
		}
		if (value.indexOf(':') < 0)
		{
			return parseV4(value);
		}
		for (int i = 0; i < value.length(); i++)
		{
			char c = value.charAt(i);
			if (!(c == ':' || c == '.' || Character.digit(c, 16) >= 0))
			{
				return Optional.empty();
			}
		}
		try
		{
			// a literal containing ':' is parsed as IPv6 and never triggers a DNS lookup
			return Optional.of(InetAddress.getByName(value));
		}
		catch (UnknownHostException e)
		{
			return Optional.empty();
		}
	}

	private static Optional<InetAddress> parseV4(String value)
	{
		String[] parts = value.split("\\.", -1);
		if (parts.length != 4)
		{
			return Optional.empty();
		}
		byte[] bytes = new byte[4];
		for (int i = 0; i < 4; i++)
		{
			String part = parts[i];
			if (part.isEmpty() || part.length() > 3 || (part.length() > 1 && part.charAt(0) == '0'))
			{
				return Optional.empty();
			}
			int octet = 0;
			for (int c = 0; c < part.length(); c++)
			{
				int digit = part.charAt(c) - '0';
				if (digit < 0 || digit > 9)
				{
					return Optional.empty();
				}
				octet = octet * 10 + digit;
			}
			if (octet > 255)
			{
				return Optional.empty();
			}
			bytes[i] = (byte) octet;
		}
		try
		{
			return Optional.of(InetAddress.getByAddress(bytes));
		}
		catch (UnknownHostException e)
		{
			return Optional.empty();
		}
	}

	/**
	 * @param address a parsed literal
	 * @return true when the address is globally routable and so can have a location
	 */
	static boolean isPublic(InetAddress address)
	{
		if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress() || address.isSiteLocalAddress() || address.isMulticastAddress())
		{
			return false;
		}
		byte[] b = address.getAddress();
		if (b.length == 4)
		{
			int a = b[0] & 0xff;
			int c = b[1] & 0xff;
			int d = b[2] & 0xff;
			return !(a == 0                                        // "this network"
			         || a == 100 && (c & 0xc0) == 64               // 100.64.0.0/10 carrier-grade NAT
			         || a == 192 && c == 0 && d == 0               // 192.0.0.0/24 protocol assignments
			         || a == 192 && c == 0 && d == 2               // 192.0.2.0/24 documentation
			         || a == 198 && (c & 0xfe) == 18               // 198.18.0.0/15 benchmarking
			         || a == 198 && c == 51 && d == 100            // 198.51.100.0/24 documentation
			         || a == 203 && c == 0 && d == 113             // 203.0.113.0/24 documentation
			         || a >= 240);                                 // 240.0.0.0/4 reserved and broadcast
		}
		if ((b[0] & 0xfe) == 0xfc)
		{
			return false; // fc00::/7 unique local
		}
		if (b[0] == 0x20 && b[1] == 0x01 && b[2] == 0x0d && b[3] == (byte) 0xb8)
		{
			return false; // 2001:db8::/32 documentation
		}
		if (b[0] == 0x01 && b[1] == 0 && b[2] == 0 && b[3] == 0 && b[4] == 0 && b[5] == 0 && b[6] == 0 && b[7] == 0)
		{
			return false; // 100::/64 discard
		}
		for (int i = 0; i < 12; i++)
		{
			if (b[i] != 0)
			{
				return true;
			}
		}
		return false; // ::/96 deprecated IPv4-compatible
	}
}
