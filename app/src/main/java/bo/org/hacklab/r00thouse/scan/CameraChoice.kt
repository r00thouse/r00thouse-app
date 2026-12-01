package bo.org.hacklab.r00thouse.scan

/**
 * Chooses which camera to open. Phones like the Xperia Sola ship a single back
 * camera while the store defaults to the front one, so the preference has to
 * fall back to whatever the device actually has — and the settings screen has
 * to show only the options that exist, instead of offering a facing that would
 * silently open the other camera.
 *
 * Kept free of Android types so the rules can be unit tested.
 */
object CameraChoice {

    /** One camera as Camera1 sees it: an id and a CAMERA_FACING_* value. */
    data class Device(val id: Int, val facing: Int)

    const val BACK = 0
    const val FRONT = 1

    /**
     * The camera to open, or null when the device has none: the remembered id
     * when it still exists, else the requested facing, else the other facing.
     * A single camera device therefore always wins whatever the preference is.
     */
    fun pick(savedId: Int, preferredFacing: Int, devices: List<Device>): Int? {
        if (devices.isEmpty()) return null
        devices.firstOrNull { it.id == savedId }?.let { return it.id }
        devices.firstOrNull { it.facing == preferredFacing }?.let { return it.id }
        val other = if (preferredFacing == FRONT) BACK else FRONT
        devices.firstOrNull { it.facing == other }?.let { return it.id }
        return devices.first().id
    }

    /** True when the device has a camera on [facing]. */
    fun hasFacing(facing: Int, devices: List<Device>): Boolean =
        devices.any { it.facing == facing }

    /** The facing to store and show: the preferred one when it exists. */
    fun effectiveFacing(preferredFacing: Int, devices: List<Device>): Int? {
        if (devices.isEmpty()) return null
        if (hasFacing(preferredFacing, devices)) return preferredFacing
        return devices.first().facing
    }
}
