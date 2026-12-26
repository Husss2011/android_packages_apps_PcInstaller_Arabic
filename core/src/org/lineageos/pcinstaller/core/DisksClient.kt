package org.lineageos.pcinstaller.core

import java.io.IOException

/** What pc-disksd's LIST says about a disk (the fields the installer reads). */
data class DiskRow(
    val name: String,
    val model: String,
    val size: Long,
    val transport: String,
    val isRemovable: Boolean,
    val isReadOnly: Boolean,
    val isOptical: Boolean,
    val isLoop: Boolean,
    val hasMedia: Boolean,
    /** gpt, mbr or none. */
    val table: String,
    /** The running installed system starts from this disk. */
    val holdsInstall: Boolean,
)

/** number 0: the whole disk holds the file system. */
data class DiskPartRow(
    val name: String,
    val disk: String,
    val number: Int,
    val fs: String,
    val isEsp: Boolean,
    val size: Long = 0,
    /** Mounted anywhere (pc-disksd refuses to shrink most file systems while mounted). */
    val isMounted: Boolean = false,
    /** The running system or the live drive: pc-disksd never changes it. */
    val isProtected: Boolean = false,
    /** MBR logical and extended entries are not resized. */
    val isInner: Boolean = false,
)

/** Free space between partitions, in bytes. */
data class FreeGap(val disk: String, val start: Long, val size: Long, val isExtended: Boolean)

/** shrinkable: the file systems pc-disksd can shrink on this system (LIST's shrinks=, their tools are in the build). */
data class DisksSnapshot(
    val disks: List<DiskRow>,
    val parts: List<DiskPartRow>,
    val gaps: List<FreeGap>,
    val shrinkable: Set<String> = emptySet(),
)

/** How far a partition can shrink (RESIZE_INFO): min is the smallest size its file system takes, in bytes. */
data class ShrinkLimits(val min: Long, val size: Long)

/** The steps pc-disksd reports while it creates a partition. */
enum class DiskStep(val wire: String, val share: Double) {
    TABLE("table", 0.25), WIPE("wipe", 0.5), FORMAT("format", 0.85), TYPE("type", 1.0),
    /** RESIZE: the file system step (shrinking reports it before TABLE; DiskPreparation has its own shares). */
    FILESYSTEM("filesystem", 0.0), UNKNOWN("", 0.0);

    companion object {
        fun fromWire(wire: String?): DiskStep = entries.firstOrNull { it.wire == wire } ?: UNKNOWN
    }
}

/**
 * One connection to pc-disksd (packages/apps/PcDisks, socket pc_disksd), the same line protocol as pc-installd's.
 * Implementations block; call them off the main thread. Errors come back as the installer's own InstallError.
 */
class DisksClient(private val transport: Transport) {

    fun list(): DaemonResult<DisksSnapshot> = request("LIST") { lines ->
        DisksSnapshot(
            lines.filter { it.word == "DISK" }.map { it.toDiskRow() },
            lines.filter { it.word == "PART" }.map { it.toDiskPartRow() },
            lines.filter { it.word == "FREE" }.map { it.toFreeGap() },
            lines.last { it.word == "OK" }["shrinks"].orEmpty().split(',').filter { it.isNotEmpty() }.toSet(),
        )
    }

    /** RESIZE_INFO: the smallest size the partition's file system can shrink to. */
    fun shrinkLimits(partition: String, size: Long): DaemonResult<ShrinkLimits> =
        request("RESIZE_INFO", "part" to partition) { lines -> ShrinkLimits(lines.last { it.word == "OK" }.long("min"), size) }

    /** RESIZE to a smaller size: the file system first, then the partition entry. */
    fun shrink(partition: String, size: Long, onStep: (DiskStep) -> Unit): DaemonResult<Unit> =
        request("RESIZE", "part" to partition, "size" to size, onLine = { m -> m.reportStep(onStep) }) { }

    /** Erases the disk and writes an empty table; nothing of the disk may be in use. */
    fun newTable(disk: String, kind: String): DaemonResult<Unit> = request("NEW_TABLE", "disk" to disk, "type" to kind) { }

    /** A primary partition in a free gap, formatted with fs (ext4, vfat...); the reply holds its name. */
    fun createPartition(
        disk: String, start: Long, size: Long, fs: String, label: String, onStep: (DiskStep) -> Unit,
    ): DaemonResult<String> = request(
        "CREATE", "disk" to disk, "start" to start, "size" to size, "fs" to fs, "label" to label,
        onLine = { m -> m.reportStep(onStep) },
    ) { lines -> lines.last { it.word == "OK" }["part"].orEmpty() }

    /** The partition's GPT type GUID. */
    fun setPartitionType(partition: String, type: String): DaemonResult<Unit> =
        request("EDIT_PART", "part" to partition, "type" to type) { }

    fun deletePartition(partition: String): DaemonResult<Unit> = request("DELETE", "part" to partition) { }

    private fun <T> request(
        word: String,
        vararg fields: Pair<String, Any>,
        onLine: (Message) -> Unit = {},
        build: (List<Message>) -> T,
    ): DaemonResult<T> = try {
        transport.send(LineCodec.format(word, *fields))
        readReply(onLine, build)
    } catch (e: IOException) {
        DaemonResult.Failed(InstallError.DAEMON_UNREACHABLE)
    }

    private fun <T> readReply(onLine: (Message) -> Unit, build: (List<Message>) -> T): DaemonResult<T> {
        val lines = mutableListOf<Message>()
        while (true) {
            val m = transport.readLine()?.let(LineCodec::parse) ?: return DaemonResult.Failed(InstallError.DAEMON_UNREACHABLE)
            when (m.word) {
                "OK" -> return DaemonResult.Ok(build(lines + m))
                "ERR" -> return DaemonResult.Failed(DISK_ERRORS[m["code"]] ?: InstallError.UNKNOWN)
            }
            onLine(m)
            lines += m
        }
    }

    private companion object {
        /** pc-disksd's error codes (its README, "Errors") as the installer names them; the rest stay UNKNOWN. */
        val DISK_ERRORS = mapOf(
            "busy" to InstallError.DISK_BUSY, "mounted" to InstallError.DISK_BUSY, "protected" to InstallError.DISK_BUSY,
            "kernel_busy" to InstallError.DISK_BUSY, "no_space" to InstallError.NO_SPACE,
            "not_found" to InstallError.UNKNOWN_PARTITION, "ntfs_hibernated" to InstallError.NTFS_HIBERNATED,
            "ntfs_dirty" to InstallError.NTFS_DIRTY,
        )
    }
}

private fun Message.reportStep(onStep: (DiskStep) -> Unit) {
    if (word != "STEP") return
    onStep(DiskStep.fromWire(this["step"]))
}

private fun Message.toDiskRow() = DiskRow(
    name = this["name"].orEmpty(), model = this["model"].orEmpty(), size = long("size"),
    transport = this["transport"].orEmpty(), isRemovable = flag("removable"), isReadOnly = flag("read_only"),
    isOptical = flag("optical"), isLoop = flag("loop"), hasMedia = flag("media"), table = this["table"].orEmpty(),
    holdsInstall = flag("install"),
)

private fun Message.toDiskPartRow() = DiskPartRow(
    this["name"].orEmpty(), this["disk"].orEmpty(), long("number").toInt(), this["fs"].orEmpty(), flag("esp"),
    size = long("size"), isMounted = long("mounts") > 0, isProtected = flag("system") || flag("install"),
    isInner = flag("logical") || flag("extended"),
)

private fun Message.toFreeGap() = FreeGap(this["disk"].orEmpty(), long("start"), long("size"), flag("extended"))
