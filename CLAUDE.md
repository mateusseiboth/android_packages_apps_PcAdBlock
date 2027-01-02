# PcAdBlock: notes for agents

- No Android build here (`m`, `lunch`, soong, ninja): never, and never on the build machine. Check with
  `tools/typecheck.sh` (`PCADBLOCK_JARS=<dir with framework.jar>`). JVMs at
  -Xmx1.5g or less.
- The owner asked for no tests in this project, except the host names part, asked with tests (`core/tests`,
  `core/run_tests.sh`). Keep the pure logic in `core/`.
- Names start with an English verb or prefix. Tables over if/else (`ListParser.FORMATS`,
  `ConfigCodec.LINE_HANDLERS`, `AdBlockProvider.changes`).
- Nothing under /system is written: init bind-mounts the hosts file (daemon/pc-adblock.rc), on the two properties
  AdBlockEngine sets; only init may mount on /system files under SELinux. The shared directory is
  `/data/misc/pc-dnsfilter` (contract with the network manager: `app-rules.json` and `host-names`, README).
- This component is the only one that binds over /system/etc/hosts: the network manager's host names are folded into
  the same file, and keep it bound with ad blocking off.
- A bigger list must never be held in memory: stream it (`ListDownloader`, `HostsBuilder`).
- UI text lives in Settings (branch `adblock-root`), not here.
- Not run on a device yet (no build was allowed): `core/` was run on the host (parser, dedupe of 1.2 million
  names under a 96 MB heap); the bind mount, the init service, the provider and the Settings page were not.
- Commits: small, one topic, English, no AI attribution lines.
