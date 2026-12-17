import { describe, expect, it } from "vitest";
import { ipKey } from "~/infra/http/visitor.server";

describe("ipKey", () => {
  it("keeps IPv4, also when written inside IPv6", () => {
    expect(ipKey("203.0.113.7")).toBe("203.0.113.7");
    expect(ipKey("::ffff:203.0.113.7")).toBe("203.0.113.7");
  });

  it("groups IPv6 by its /64 prefix, with the same key as the backend's IpAddress", () => {
    expect(ipKey("2001:db8:1:2::1")).toBe("20010db800010002::/64");
    expect(ipKey("2001:0DB8:0001:0002:ffff:ffff:ffff:ffff")).toBe("20010db800010002::/64");
    expect(ipKey("2001:db8::")).toBe("20010db800000000::/64");
    expect(ipKey("::1")).toBe("0000000000000000::/64");
  });

  it("returns anything else unchanged", () => {
    for (const value of ["exemplo.com", "a:b:exemplo", ""]) expect(ipKey(value)).toBe(value);
  });
});
