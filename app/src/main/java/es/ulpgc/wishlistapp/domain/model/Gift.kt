package es.ulpgc.wishlistapp.domain.model

data class Gift(
    val id: String = "",
    val listId: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val priority: GiftPriority = GiftPriority.MEDIUM,
    val description: String = "",
    val productUrl: String = "",
    val imageUrl: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
