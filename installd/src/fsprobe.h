/* Which file system a partition holds, from the signatures in its first bytes (a small blkid). */
#pragma once
#include <stddef.h>

/* Enough to reach the btrfs superblock at 64 KiB. */
#define PROBE_BYTES (68 * 1024)

struct fs_info {
	char type[16]; /* ext4 f2fs btrfs erofs ntfs exfat vfat iso9660 swap bitlocker luks lvm raid unknown */
	char label[64];
	char uuid[40]; /* as GRUB's search --fs-uuid prints it; empty when GRUB has none for the type */
};

/* 0 when a signature matched; otherwise -1 with type "unknown". */
int probe_fs(const unsigned char *buf, size_t len, struct fs_info *out);

/* A disk written with an ISO image (dd, Rufus in DD mode, a CD) has ISO 9660's primary volume descriptor at 32 KiB. */
#define ISO_ID_END (32768 + 2048)

/* The volume name and creation time of that descriptor ("LINEAGE_PC/2026122316040000"): the same on every disk the
 * same ISO was written to, and it stays when the drive comes back under another name. 0 when buf holds one. */
int parse_iso_id(const unsigned char *buf, size_t len, char *out, size_t cap);
