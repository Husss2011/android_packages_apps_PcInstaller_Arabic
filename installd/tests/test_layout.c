#include <stdlib.h>

#include "check.h"
#include "fakesys.h"
#include "layout.h"

/* An install folder after an update and a reboot: the system, its data, patches, add-ons, the kept loaders, and
 * what the previous system starts with. */
static const char *setup_folder(void)
{
	fake_setup();
	fake_sh("mkdir -p %1$s/patches %1$s/addons %1$s/boot %1$s/system.old/etc && touch %1$s/install-aaaa.id"
		" %1$s/patches/p.img %1$s/addons/10-google-apps.img %1$s/boot/grubx64.efi",
		"lineage");
	fake_sh("cd %s && printf 1234 > system.img && printf 12 > data.img && printf K > kernel && printf I > initrd.img"
		" && printf OLDSYS > system.old.img && printf 123 > system.old/etc/build.prop && printf KO > kernel.old"
		" && printf IOLD > initrd.old.img",
		"lineage");
	return fake_path("lineage");
}

static int has_name(const char *const *names, int count, const char *name)
{
	for (int i = 0; i < count; i++)
		if (!strcmp(names[i], name))
			return 1;
	return 0;
}

static void the_previous_system_and_its_kernel_go(void)
{
	const char *names[PREVIOUS_FILES_MAX];
	const char *dir = setup_folder();
	int count = find_previous_files(dir, &(struct previous_keep){ 0 }, names);
	CHECK(count == 4);
	CHECK(has_name(names, count, "system.old.img"));
	CHECK(has_name(names, count, "system.old"));
	CHECK(has_name(names, count, "kernel.old"));
	CHECK(has_name(names, count, "initrd.old.img"));
	/* 6 (system.old.img) + 3 (system.old/) + 2 (kernel.old) + 4 (initrd.old.img) */
	CHECK(measure_previous_files(dir, names, count) == 15);
	fake_teardown();
}

static void nothing_goes_while_the_previous_system_runs(void)
{
	const char *names[PREVIOUS_FILES_MAX];
	const char *dir = setup_folder();
	CHECK(find_previous_files(dir, &(struct previous_keep){ .is_previous = 1 }, names) == 0);
	fake_teardown();
}

static void a_staged_update_keeps_the_kernel_for_the_next_previous_system(void)
{
	const char *names[PREVIOUS_FILES_MAX];
	const char *dir = setup_folder();
	fake_sh("touch %s/system.new.img", "lineage");
	int count = find_previous_files(dir, &(struct previous_keep){ 0 }, names);
	CHECK(count == 2);
	CHECK(has_name(names, count, "system.old.img"));
	CHECK(has_name(names, count, "system.old"));
	CHECK(!has_name(names, count, "system.new.img"));
	fake_teardown();
}

static void a_patched_kernel_keeps_the_one_remove_patch_puts_back(void)
{
	const char *names[PREVIOUS_FILES_MAX];
	const char *dir = setup_folder();
	int count = find_previous_files(dir, &(struct previous_keep){ .kernel_patched = 1 }, names);
	CHECK(count == 3);
	CHECK(!has_name(names, count, "kernel.old"));
	CHECK(has_name(names, count, "initrd.old.img"));
	count = find_previous_files(dir, &(struct previous_keep){ .initrd_patched = 1 }, names);
	CHECK(count == 3);
	CHECK(has_name(names, count, "kernel.old"));
	CHECK(!has_name(names, count, "initrd.old.img"));
	fake_teardown();
}

static void only_what_exists_is_listed(void)
{
	const char *names[PREVIOUS_FILES_MAX];
	const char *dir = setup_folder();
	fake_sh("cd %s && rm -rf system.old kernel.old initrd.old.img", "lineage");
	int count = find_previous_files(dir, &(struct previous_keep){ 0 }, names);
	CHECK(count == 1);
	CHECK(has_name(names, count, "system.old.img"));
	CHECK(measure_previous_files(dir, names, count) == 6);
	fake_sh("rm %s/system.old.img", "lineage");
	CHECK(find_previous_files(dir, &(struct previous_keep){ 0 }, names) == 0);
	fake_teardown();
}

int main(void)
{
	RUN(the_previous_system_and_its_kernel_go);
	RUN(nothing_goes_while_the_previous_system_runs);
	RUN(a_staged_update_keeps_the_kernel_for_the_next_previous_system);
	RUN(a_patched_kernel_keeps_the_one_remove_patch_puts_back);
	RUN(only_what_exists_is_listed);
	return CHECK_DONE();
}
