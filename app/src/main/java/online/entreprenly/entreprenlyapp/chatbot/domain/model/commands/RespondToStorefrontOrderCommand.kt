package online.entreprenly.entreprenlyapp.chatbot.domain.model.commands

data class RespondToStorefrontOrderCommand(val orderId: Long, val confirmed: Boolean)
