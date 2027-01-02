# PcAdBlock: system-wide ad blocking for LineageOS for PCs

Blocks ad and tracker domains for the apps of the whole device, from the **block lists the person adds by
URL** (hosts lists such as StevenBlack's, plain domain lists, and `||domain^` adblock rules), minus an allow
list, plus a block list of their own. Lists update once a day and on demand.

It has no screen. Its interface is **Settings > Network & internet > Ad blocking** (packages/apps/Settings,
branch `adblock-root`): the switch, the lists (add, remove, enable each), Update now, the time of the last
update, how many domains are blocked, the allow list and the person's own blocks.

## What the person sees

- A blocked name does not resolve: the app gets the address 0.0.0.0, so the connection fails at once and the
  ad does not load (a page shows an empty slot or a connection error for that item only).
- Switch off: the system's own hosts file is back immediately.
- Allowing `example.com` also allows every name under it (`ads.example.com`). Blocking `ads.example.com`
  blocks exactly that name (a hosts file has no wildcards).

## How it blocks, and why this mechanism

How a name is resolved in this tree (read, not guessed):

1. An app calls `getaddrinfo`/`gethostbyname`. bionic's client sends it over `/dev/socket/dnsproxyd` to
   **netd**, where the DnsResolver module runs the lookup (`packages/modules/DnsResolver/getaddrinfo.cpp`).
2. `explore_fqdn` calls `files_getaddrinfo` **first**, which reads `_PATH_HOSTS` = `/system/etc/hosts`
   (`bionic/libc/include/netdb.h`). Only when that finds nothing does it go to DNS
   (`dns_getaddrinfo`, which is where Private DNS/DoT and the network's servers apply).
   `gethostbyname` does the same through `_hf_gethtbyname2` (`sethostent.cpp`).

So a name in `/system/etc/hosts` is answered before any network or Private DNS code runs, for every app that
uses the system resolver (Java `InetAddress`, OkHttp, WebView, native code, the Chromium that uses the system
resolver). The options weighed:

| Option | Blocks | Risk |
| --- | --- | --- |
| **Generated hosts file bound over `/system/etc/hosts`** (chosen) | every app on the system resolver, also with Private DNS on | no system code changed; one small root helper; per-lookup cost grows with the list |
| A hook in DnsResolver | the same, plus fast lookups and per-app rules | a patch in a mainline module (a fork we cannot create here, signed APEX); a bug takes DNS down for everything |
| A local DNS filter (VPN service) | the same | takes the device's one VPN slot, conflicts with the person's own VPN |

Chosen: the hosts file. init binds `/data/misc/pc-dnsfilter/hosts` over `/system/etc/hosts`
(`daemon/pc-adblock.rc`) at boot and again after every rebuild; with the switch off it removes the bind, so the system
file is back untouched. Nothing under `/system` is ever written. The app tells init through two properties:
`persist.sys.pc.adblock.enabled` (1 or 0, kept across reboots) and `sys.pc.adblock.generation` (a new value after every
rebuild). Only init may mount on /system files under SELinux enforcing, so there is no helper of our own.

### Not covered

- Apps that resolve names themselves: Chrome/Chromium with **Secure DNS (DNS over HTTPS)** on, Firefox with
  its DoH, any app with its own resolver or a hard-coded address. Turn their own secure DNS off to be covered.
- Another VPN or proxy that resolves names far away (the name never reaches this device's resolver).
- Addresses used directly (no name), and ads served from the same name as the content.
- IPv6-only lookups (`AF_INET6` hints) of a blocked name skip the `0.0.0.0` line and go to DNS; lookups that
  accept either family (what apps do) are covered.
- Speed: bionic's hosts reader scans the whole file on each lookup. Lines hold up to 900 bytes of names to
  keep it quick, and a list of 100,000 to 300,000 names is fine; a list of a million names will slow every
  first lookup of a name by tens of milliseconds. Prefer one or two focused lists.
- Per-app rules (below) cannot be done in a hosts file.

## Update and memory

`ListDownloader` reads a list line by line from the connection into `lists/<id>.txt` in the app's files (names
only, normalized). `HostsBuilder` then merges: the person's blocks, the rules for every app, then each enabled
list, removing allowed names and duplicates, writing as it goes. The only thing kept in memory is a set of
64-bit hashes (`LongHashSet`, 8 bytes per name): a million names take about 16 MB, tried with a 96 MB heap.
A list over 128 MB is refused. A failed download keeps the previous copy of that list and shows the reason.

The work runs in the persistent system app (`AdBlockEngine`, one worker thread; a daily JobScheduler job and
`Update now`), never in Settings.

## The per-app rules file (for the network manager)

`/data/misc/pc-dnsfilter/app-rules.json`, written by the network manager, watched here (rebuild 2 s after it
changes):

```json
{"version":1,"rules":[{"uid":10123,"domain":"example.com","action":"block"}]}
```

`uid` -1 means every app. The directory is `system:system` mode 0775, so a system-uid writer can write it.
A hosts file does not know which app asks, so **only the rules with `uid` -1 take effect** here
(`action` `block` adds the name to the hosts file, `allow` removes it); rules for one uid are read and ignored.
Per-app domain blocking needs a hook in DnsResolver, which this component does not build (no second resolver
path).

## The host names file (for the network manager)

`/data/misc/pc-dnsfilter/host-names`, written by the network manager's Host names page (a temp file renamed over it;
removed when its list is empty), watched here like the rules file. It is a hosts file: the two stock lines, then
`address<TAB>name` per entry. `/system/etc/hosts` can carry only one bind, so this component is the only one that binds
it, and folds the host names in: they are the top of the hosts file, in place of the stock header, and their names are
allowed, so a block list cannot also answer 0.0.0.0 for them. With ad blocking off and host names present, the hosts
file is only those lines and stays bound; with neither, the system's own file is back. The resolver opens the file on
every lookup, so a change counts from the next one, with no reboot.

## Files

- `core/`: `ListParser`, `DomainName`, `LongHashSet`, `AllowRules`, `HostsWriter`, `BlockConfig`/`ConfigCodec`,
  `BlockStatus`/`StatusCodec`, `AppRules`, `HostNameLines` (plain Kotlin; host tests of the host names part in
  `core/tests`).
- `src/`: `AdBlockApp`, `AdBlockEngine`, `ListDownloader`, `HostsBuilder`, `AdBlockStore`, `UpdateJobService`,
  `AdBlockProvider` (the calls Settings makes; only the system uid is answered).
- `daemon/`: `pc-adblock.rc` (init's binds), `sepolicy/private`.

```
tools/typecheck.sh          # PCADBLOCK_JARS=<dir with framework.jar>
core/run_tests.sh           # ANDROID_BUILD_TOP=<tree> from a worktree
```

## Test in the VM

1. Settings > Network & internet > Ad blocking. Add `https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts`
   (or any hosts list); switch on. The list shows its count after a few seconds; "Blocked domains" fills.
2. `adb shell ping -c1 ads.example-from-the-list` (a name from the list): `0.0.0.0`. A normal site still
   resolves. `adb shell grep -c . /system/etc/hosts` shows the big file; `adb shell mount | grep etc/hosts`.
3. Allow list: add a name from the list, it resolves again. Block list: add `example.org`, it fails.
4. Switch off: `/system/etc/hosts` is the two-line system file again, the names resolve.
5. Reboot with it on: the bind is back before apps start (check with `mount`).
6. Chrome with Secure DNS on still shows the ads (documented above).
