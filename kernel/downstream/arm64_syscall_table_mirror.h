// SPDX-License-Identifier: GPL-2.0-only
/*
 * Copyright (C) 2026 \xx
 *
 * This file is a downstream extension and NOT affiliated, endorsed by,
 * or maintained by the official KernelSU developers.
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License version 2 as
 * published by the Free Software Foundation.
 *
 */

/**
 *  syscall_table_mirror - lets own the full table ourselves.
 *
 *  Due to some kernel protection bullshit, vmapping as writable is no go.
 *  either by straight up blocking EL2 MMU access or due to integrity checks. (e.g. checksums against the table)
 *
 *  This method explores replacing the page adrp loads around ~el0_svc.
 *
 *  * 4.14 and older (pre syscall wrapper, aligned to 4096, natural adrp alignment)
 *  ffffff8010083f80 <el0_svc>:
 *  ffffff8010083f80: b000f11b     	adrp	x27, 0xffffff8011ea4000 <sys_call_table> << we replace this
 *  ffffff8010083f84: 2a0803fa     	mov	w26, w8
 *  ffffff8010083f88: 52803759     	mov	w25, #0x1ba     // =442
 *
 *  * 4.19+ (with syscall wrapper, access is not page aligned, offset by add insn after adrp)
 *  ffffff80100b0c6c <el0_svc_handler>:
 *  ffffff80100b0c6c: a9bf7bfd     	stp	x29, x30, [sp, #-0x10]!
 *  ffffff80100b0c70: 910003fd     	mov	x29, sp
 *  ffffff80100b0c74: 14000008     	b	0xffffff80100b0c94
 *  ffffff80100b0c78: d503201f     	nop
 *  ffffff80100b0c7c: b9404001     	ldr	w1, [x0, #0x40]
 *  ffffff80100b0c80: f000b7c2     	adrp	x2, 0xffffff80117ab000	<< page where sys_call_table lies, we replace this
 *  ffffff80100b0c84: 913a0042     	add	x2, x2, #0xe80		<< offset
 *  ffffff80100b0c88: 9400001a     	bl	0xffffff80100b0cf0 <el0_svc_common>
 *  ffffff80100b0c8c: ...
 *
 *  due to that offset on 4.19+ we have to prepare and copy 2x 4096, basically as allowance for the offset.
 *  
 *  tested to work on:
 *	- 4.14 ~ 6.12
 *
 *  Changelog:
 *	- init, 261031
 *	- fixup offsets (adrp + add reg) on 4.19+ (261101)
 *	- hunt multiple loadsites (enskye/KyeSU/commit/1828e7190), (261102)
 *	- edge-case protection, ERANGE + scan_depth thingy, (26110?)
 *
 */
#ifndef __H_ARM64_SYSCALL_TABLE_MIRROR
#define __H_ARM64_SYSCALL_TABLE_MIRROR

#if !defined(__aarch64__)
static_assert(1 == 0, "ARM64 only!");
#endif
#if LINUX_VERSION_CODE >= KERNEL_VERSION(4, 9, 0) && defined(CONFIG_KALLSYMS)

#define sct_slots 512

static uintptr_t sys_call_table_mpage[sct_slots * 2] __aligned(4096);
#if defined(CONFIG_COMPAT)
static uintptr_t compat_sys_call_table_mpage[sct_slots * 2] __aligned(4096);
#endif

static int arm64_adrp_patch(uintptr_t target_table, uintptr_t insn_addr_start, ptrdiff_t scan_depth, void *new_page, void *new_table)
{
	uintptr_t insn_p = insn_addr_start;
	uintptr_t insn_end = insn_addr_start + scan_depth;
	uint32_t raw_insn = 0;
	uint32_t patched = 0; // # of sites patched

scan:
	if (insn_p >= insn_end)
		goto bail;

	if (copy_from_kernel_nofault((void *)&raw_insn, (void *)insn_p, sizeof(uint32_t)))
		goto increment;

	// aarch64_insn_is_##abbr, arch/arm64/include/asm/insn.h
	if (!aarch64_insn_is_adrp(raw_insn))
		goto increment;

	pr_info("%s: 0x%lx insn is adrp! .inst 0x%lx \n", __func__, insn_p, raw_insn);

	uintptr_t pc_pg = insn_p & ~0xFFFUL; // target, aligned to 4096
	uintptr_t tgt = pc_pg + (long)aarch64_insn_adrp_get_offset(raw_insn);

	pr_info("%s: tgt: 0x%lx target_table: 0x%lx\n", __func__, tgt, target_table);
	if (tgt != (target_table & ~0xFFFUL))
		goto increment;

	/**
	 * max distance is 2^20 * 4096, signed 21bits imm per 4096
	 * however aarch64_insn_adrp_set_offset is s32 max
	 *
	 * this tigthens range check by +-scan_depth, to avoid extra logic
	 * where multiple adrp that are few insn away from each other and
	 * another 'loading the same table and one is going -ERANGE'
	 */
	int64_t offset = (int64_t)new_page - (int64_t)pc_pg;
	if (!patched && (offset < (-0x80000000LL + __builtin_labs(scan_depth)) || offset > (0x7fffffffLL - __builtin_labs(scan_depth))))
		return -ERANGE;

	pr_info("%s: tgt 0x%lx to new_page: 0x%lx in range! (delta: %ld bytes)\n",  __func__, tgt, (uintptr_t)new_page, offset);

	uint32_t new_insn = aarch64_insn_adrp_set_offset(raw_insn, (int32_t)offset);

	pr_info("%s: new_insn: .inst 0x%lx \n", __func__, new_insn);

	void *arr_addr[] = { (void *)insn_p };
	uint32_t arr_insn[] = { new_insn };
	
	int res = aarch64_insn_patch_text(arr_addr, arr_insn, 1);
	pr_info("%s: patched insn! ret: %d\n", __func__, res);
	if (!res)
		patched++;

increment:
	insn_p = insn_p + sizeof(uint32_t);
	goto scan;

bail:
	if (!patched) {
		pr_info("%s: insn not found!\n", __func__);
		return -ENOENT;	
	}

	pr_info("%s: target_table: 0x%lx mirror_table: 0x%lx patch_count: %u \n", __func__, target_table, (uintptr_t)new_table, patched);
	return 0;
}

static int mirror_one_table(uintptr_t orig_sct, void *mpage, uintptr_t *sct_slot,
			    const char *const syms[], const ptrdiff_t depths[], size_t count)
{
	if (!orig_sct)
		return -EINVAL;

	uintptr_t base = orig_sct & ~0xFFFUL;
	uintptr_t offset = orig_sct & 0xFFFUL;
	void *new_table = mpage + offset;
	bool any_patched = false;

	if (!!copy_from_kernel_nofault(mpage, (void *)base, 4096 * 2))
		return -EFAULT;

	pr_info("%s: addr: 0x%lx base: 0x%lx offset: %lu \n", __func__, orig_sct, base, offset);

	for (size_t i = 0; i < count; i++) {
		uintptr_t target = kallsyms_lookup_name(syms[i]);
		if (!target)
			continue;

		ssize_t new_scan_depth = ksu_get_ksym_size(target, depths[i]);
		pr_info("%s: target: %s @ 0x%lx sz: %zu\n", __func__, syms[i], target, new_scan_depth);

		int ret = arm64_adrp_patch(orig_sct, target, new_scan_depth, mpage, new_table);
		if (!ret)
			any_patched = true;
	}

	if (!any_patched)
		return -ENOENT;

	patch_ptr_slot_kick_cpu((void **)sct_slot, new_table);
	pr_info("%s: table mirrored! adrp insn patched!\n", __func__);
	return 0;
}

static void try_mirror_syscall_table(void)
{
#if LINUX_VERSION_CODE >= KERNEL_VERSION(4, 19, 0)
	static const char *const native_syms[] = { "do_el0_svc", "el0_svc_handler", "el0_svc" };
	static const ptrdiff_t native_depths[] = { 64 * 4, 64 * 4, 256 * 4 };
	mirror_one_table((uintptr_t)native_sct, (void *)sys_call_table_mpage,
			 (uintptr_t *)&native_sct, native_syms, native_depths,
			 ARRAY_SIZE(native_syms));

#if defined(CONFIG_COMPAT)
	static const char *const compat_syms[] = { "do_el0_svc_compat", "el0_svc_compat_handler", "el0_svc_compat" };
	static const ptrdiff_t compat_depths[] = { 64 * 4, 64 * 4, 256 * 4 };
	mirror_one_table((uintptr_t)compat_sct, (void *)compat_sys_call_table_mpage,
			 (uintptr_t *)&compat_sct, compat_syms, compat_depths,
			 ARRAY_SIZE(compat_syms));
#endif
#else
	static const char *const native_syms[] = { "el0_svc" };
	static const ptrdiff_t native_depths[] = { 16 * 4 };
	mirror_one_table((uintptr_t)native_sct, (void *)sys_call_table_mpage,
			 (uintptr_t *)&native_sct, native_syms, native_depths,
			 ARRAY_SIZE(native_syms));

#if defined(CONFIG_COMPAT)
	static const char *const compat_syms[] = { "el0_svc_compat" };
	static const ptrdiff_t compat_depths[] = { 16 * 4 };
	mirror_one_table((uintptr_t)compat_sct, (void *)compat_sys_call_table_mpage,
			 (uintptr_t *)&compat_sct, compat_syms, compat_depths,
			 ARRAY_SIZE(compat_syms));
#endif
#endif
}

#else /* < 4.9 */
#define try_mirror_syscall_table()	do { } while(0)
#endif

#endif // __H_ARM64_SYSCALL_TABLE_MIRROR

