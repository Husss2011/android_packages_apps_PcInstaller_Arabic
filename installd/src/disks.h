/* The partitions pc-installd offers: file system, label, size, free space, ESP and live source. */
#pragma once
#include "model.h"
#include "parttable.h"
#include "sysops.h"

int find_partitions(const struct sys_env *env, const struct sys_ops *ops, struct partition *out, int max);
const struct partition *find_partition(const struct partition *parts, int count, const char *name);
/* A FAT ESP that mounted, never on the live drive nor on a disk written with an ISO image: the one on the target's disk,
 * else the one the firmware starts first (boot_rank), else one on an internal disk, else any other. */
const struct partition *find_esp(const struct partition *parts, int count, const struct partition *target);
/* The ESP firmware updates write UEFI capsules to (pc-installd --mount-esp): find_esp's choice for the running install's
 * partition (running_part, e.g. nvme0n1p3), read without mounting any partition. -1 when there is none. */
int find_running_esp(const struct sys_env *env, const struct sys_ops *ops, const char *running_part,
		     struct partition *out);
/* source: the live source's partition, or its whole disk; every partition on it is marked. */
void apply_source_mark(struct partition *parts, int count, const char *source);
/* Marks every disk with a live system (install-live.id) as the source: the fallback when the medium we booted from is
 * not known. */
void apply_live_markers(struct partition *parts, int count);
/* Marks every disk that holds the ISO we booted from (source_iso_id, may be empty) or another copy of our live ISO,
 * whatever name the kernel gave it. */
void apply_iso_marks(struct partition *parts, int count, const char *source_iso_id);
/* The ISO id (fsprobe.h parse_iso_id) of the device /dev/block/<name>; 0 when it holds one. */
int read_iso_id(const struct sys_env *env, const char *name, char *out, size_t cap);
/* A disk that leaves with the person: removable media, anything behind USB, or an SD card. */
int is_removable_disk(const struct sys_env *env, const char *disk);
unsigned read_block_size(const struct sys_env *env, const char *disk);
int read_part_table(const struct sys_env *env, const char *disk, struct part_table *t);
