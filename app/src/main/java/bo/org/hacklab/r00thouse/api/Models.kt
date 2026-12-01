package bo.org.hacklab.r00thouse.api

import org.json.JSONArray
import org.json.JSONObject

data class Me(
    val kind: String,
    val name: String,
    val scope: String,
    val expiresAt: String?
) {
    val isKiosk: Boolean = scope.split(',').map { it.trim() }.any { it == "kiosk" }
}

data class ServerInfo(
    val version: String?,
    val capabilities: List<String>
)

data class Member(
    val id: Long,
    val displayName: String,
    val username: String,
    val canBorrow: Boolean
)

data class MemberPage(
    val members: List<Member>,
    val total: Int
) {
    val hasMore: Boolean get() = total > members.size
}

data class Item(
    val code: String,
    val codePretty: String,
    val name: String?,
    val category: String?,
    val model: String?,
    val serial: String?,
    val location: String?,
    val status: String,
    val qty: Int,
    val qtyMode: String?,
    val photoCount: Int,
    val mainPhotoUrl: String?,
    val leaseable: Boolean,
    val forSale: Boolean,
    val heldBy: String?,
    val thanksTo: String?,
    val notes: String?,
    val createdAt: String?,
    val updatedAt: String?,
    val deleted: Boolean
) {
    val isBrokenOrMissing: Boolean
        get() = status == "broken" || status == "missing"

    val canLend: Boolean
        get() = leaseable && qty > 0 && !isBrokenOrMissing
}

data class Lease(
    val id: Long,
    val code: String?,
    val memberId: Long,
    val memberName: String?,
    val memberUsername: String?,
    val qty: Int,
    val startedAt: String?,
    val dueAt: String?,
    val overdue: Boolean
)

object Json {
    fun obj(value: String): JSONObject = JSONObject(value)

    fun objOrNull(value: String?): JSONObject? = try {
        if (value.isNullOrBlank()) null else JSONObject(value)
    } catch (e: Exception) {
        null
    }

    fun arrayOrNull(o: JSONObject?, key: String): JSONArray? {
        val v = o?.opt(key) ?: return null
        return v as? JSONArray
    }

    fun membersFrom(root: JSONObject): Pair<List<Member>, Int> {
        val arr = root.optJSONArray("members")
            ?: root.optJSONArray("data")
            ?: root.optJSONArray("results")
        val list = ArrayList<Member>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(member(o))
            }
        }
        val total = root.optInt("total", root.optInt("count", list.size))
        return list to total
    }

    fun membersFromArray(arr: JSONArray): List<Member> {
        val list = ArrayList<Member>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(member(o))
        }
        return list
    }

    private fun member(o: JSONObject): Member {
        val active = when {
            o.has("active") -> o.optBoolean("active", true)
            o.has("is_active") -> o.optBoolean("is_active", true)
            else -> true
        }
        val canBorrow = if (o.has("can_borrow")) o.optBoolean("can_borrow", true) else true
        return Member(
            id = o.optLong("id"),
            displayName = o.optString("display_name", o.optString("name", "")),
            username = o.optString("username", ""),
            canBorrow = active && canBorrow
        )
    }

    fun item(o: JSONObject, fallbackCode: String): Item {
        val leaseable = when {
            o.has("leaseable") -> o.optBoolean("leaseable", true)
            o.has("lendable") -> o.optBoolean("lendable", true)
            else -> true
        }
        return Item(
            code = o.optString("code", fallbackCode).lowercase(),
            codePretty = o.optString("code_pretty", ""),
            name = o.textOrNull("name"),
            category = o.textOrNull("category"),
            model = o.textOrNull("model"),
            serial = o.textOrNull("serial"),
            location = o.textOrNull("location"),
            status = o.optString("status", "unknown"),
            qty = o.optInt("qty", o.optInt("quantity", o.optInt("shelf_qty", 0))),
            qtyMode = o.textOrNull("qty_mode"),
            photoCount = o.optInt("photo_count", 0),
            mainPhotoUrl = o.textOrNull("main_photo_url"),
            leaseable = leaseable,
            forSale = o.optBoolean("for_sale", false),
            heldBy = o.textOrNull("held_by"),
            thanksTo = o.textOrNull("thanks_to"),
            notes = o.textOrNull("notes"),
            createdAt = o.textOrNull("created_at"),
            updatedAt = o.textOrNull("updated_at"),
            deleted = o.optBoolean("deleted", false)
        )
    }

    /** optString turns a JSON null into the literal "null"; this does not. */
    private fun JSONObject.textOrNull(key: String): String? =
        if (isNull(key)) null
        else optString(key, "").takeIf { it.isNotBlank() && it != "null" }

    fun leases(root: JSONObject): List<Lease> {
        val arr = root.optJSONArray("open") ?: root.optJSONArray("leases") ?: JSONArray()
        val list = ArrayList<Lease>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val memberObj = o.optJSONObject("member")
            val memberId = o.optLong("member_id", memberObj?.optLong("id", 0L) ?: 0L)
            val name = o.optString("member_name", "").takeIf { it.isNotBlank() }
                ?: memberObj?.optString("display_name", "")?.takeIf { it.isNotBlank() }
            val username = o.optString("member_username", "").takeIf { it.isNotBlank() }
                ?: memberObj?.optString("username", "")?.takeIf { it.isNotBlank() }
            list.add(
                Lease(
                    id = o.optLong("id"),
                    code = o.optString("code", o.optString("item_code", "")).takeIf { it.isNotBlank() },
                    memberId = memberId,
                    memberName = name,
                    memberUsername = username,
                    qty = o.optInt("qty", o.optInt("quantity", 1)).coerceAtLeast(1),
                    startedAt = o.optString("started_at", o.optString("created_at", "")).takeIf { it.isNotBlank() },
                    dueAt = o.optString("due_at", o.optString("due", "")).takeIf { it.isNotBlank() },
                    overdue = o.optBoolean("overdue", false)
                )
            )
        }
        return list
    }
}
