// pc-adblock-apply: binds the generated hosts file over /system/etc/hosts, or lets go of it.
// The system resolver (netd, DnsResolver's getaddrinfo) reads /system/etc/hosts before it asks any DNS
// server, so a name in the generated file never reaches the network, with Private DNS on or off.
//   /data/misc/pc-dnsfilter/enabled holds 1 (ad blocking on, or the network manager's host names) and /data/misc/pc-dnsfilter/hosts is not empty: bind it.
//   Otherwise: the system's own file shows again.
// Idempotent: it removes its own earlier bind first, so a new file (a new inode) is picked up.
#include <errno.h>
#include <stdio.h>
#include <string.h>
#include <sys/mount.h>
#include <sys/stat.h>
#include <unistd.h>

#ifndef PC_DNSFILTER_DIR
#define PC_DNSFILTER_DIR "/data/misc/pc-dnsfilter"
#endif
#ifndef PC_HOSTS_TARGET
#define PC_HOSTS_TARGET "/system/etc/hosts"
#endif

static int isEnabled(void) {
    char c = '0';
    FILE *f = fopen(PC_DNSFILTER_DIR "/enabled", "re");
    if (!f) return 0;
    if (fread(&c, 1, 1, f) != 1) c = '0';
    fclose(f);
    return c == '1';
}

static int hasHosts(void) {
    struct stat st;
    return stat(PC_DNSFILTER_DIR "/hosts", &st) == 0 && S_ISREG(st.st_mode) && st.st_size > 0;
}

static int main_bind(void) {
    // Binds stacked by an earlier run: take them all off.
    while (umount2(PC_HOSTS_TARGET, MNT_DETACH) == 0) {}
    if (!isEnabled() || !hasHosts()) return 0;
    if (mount(PC_DNSFILTER_DIR "/hosts", PC_HOSTS_TARGET, NULL, MS_BIND, NULL) < 0) {
        fprintf(stderr, "pc-adblock-apply: bind failed: %s\n", strerror(errno));
        return 1;
    }
    return 0;
}

int main(void) { return main_bind(); }
