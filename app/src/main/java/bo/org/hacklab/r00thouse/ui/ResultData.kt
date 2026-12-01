package bo.org.hacklab.r00thouse.ui

/** Payload for the success screen; kept small so process death never restores a half flow. */
data class ResultData(
    val returned: Boolean,
    val itemName: String?,
    val codePretty: String,
    val memberName: String?,
    val dueAt: String?,
    val alreadyReturned: Boolean = false,
    val qty: Int = 1
) : java.io.Serializable
