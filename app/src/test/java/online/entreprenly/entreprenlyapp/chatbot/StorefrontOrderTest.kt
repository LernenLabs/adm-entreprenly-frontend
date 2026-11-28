package online.entreprenly.entreprenlyapp.chatbot

import kotlinx.coroutines.runBlocking
import online.entreprenly.entreprenlyapp.chatbot.application.internal.commandservices.ChatOrderCommandServiceImpl
import online.entreprenly.entreprenlyapp.chatbot.domain.model.aggregates.ChatMessage
import online.entreprenly.entreprenlyapp.chatbot.domain.model.aggregates.ChatOrder
import online.entreprenly.entreprenlyapp.chatbot.domain.model.commands.RespondToStorefrontOrderCommand
import online.entreprenly.entreprenlyapp.chatbot.domain.model.commands.SendChatMessageCommand
import online.entreprenly.entreprenlyapp.chatbot.domain.model.valueobjects.OrderStatus
import online.entreprenly.entreprenlyapp.chatbot.domain.repositories.ChatMessageRepository
import online.entreprenly.entreprenlyapp.chatbot.domain.repositories.ChatOrderRepository
import online.entreprenly.entreprenlyapp.chatbot.infrastructure.remote.assemblers.toEntity
import online.entreprenly.entreprenlyapp.chatbot.interfaces.rest.resources.ChatOrderResource
import online.entreprenly.entreprenlyapp.shared.application.result.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StorefrontOrderTest {
    private val incoming = ChatOrderResource(
        42, 12, "APP-42", emptyList(), 9.0, null, null, "PENDING", false, 0, null, null,
        storefront = true
    )

    @Test
    fun storefrontActionsAreAvailableOnlyWhilePending() {
        assertTrue(incoming.toEntity().awaitingStorefrontResponse)
        assertFalse(incoming.copy(status = "CONFIRMED").toEntity().awaitingStorefrontResponse)
        assertFalse(incoming.copy(storefront = false).toEntity().awaitingStorefrontResponse)
    }

    @Test
    fun confirmsAndCancelsWithoutTreatingTheDecisionAsPaymentOrSendingAChatMessage() = runBlocking {
        val statuses = mutableListOf<OrderStatus>()
        val orders = object : ChatOrderRepository {
            override suspend fun findAll(): Result<List<ChatOrder>> = Result.Success(emptyList())

            override suspend fun updateStatus(
                orderId: Long, status: OrderStatus, hasReceipt: Boolean
            ): Result<ChatOrder> {
                assertEquals(incoming.id, orderId)
                assertFalse(hasReceipt)
                statuses.add(status)
                return Result.Success(incoming.toEntity().copy(status = status))
            }
        }
        val messages = object : ChatMessageRepository {
            override suspend fun findByConversationId(conversationId: Long): Result<List<ChatMessage>> =
                error("The storefront decision does not read messages")

            override suspend fun send(command: SendChatMessageCommand): Result<ChatMessage> =
                error("The storefront decision does not send a WhatsApp message")
        }
        val service = ChatOrderCommandServiceImpl(orders, messages)
        service.handle(RespondToStorefrontOrderCommand(incoming.id, confirmed = true))
        service.handle(RespondToStorefrontOrderCommand(incoming.id, confirmed = false))
        assertEquals(listOf(OrderStatus.CONFIRMED, OrderStatus.CANCELLED), statuses)
    }
}
