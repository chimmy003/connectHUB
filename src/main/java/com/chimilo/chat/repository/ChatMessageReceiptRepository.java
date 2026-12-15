package com.chimilo.chat.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.chimilo.chat.dto.MessageReceiptCounts;
import com.chimilo.chat.model.ChatMessageReceipt;
import com.chimilo.chat.model.ChatMessageReceiptId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageReceiptRepository
        extends JpaRepository<ChatMessageReceipt, ChatMessageReceiptId> {
    List<ChatMessageReceipt> findByMessage_IdInAndUser_Id(Collection<UUID> messageIds, UUID userId);

    @Query("""
            select new com.chimilo.chat.dto.MessageReceiptCounts(
                receipt.message.id,
                count(receipt),
                sum(case when receipt.deliveredAt is not null then 1L else 0L end),
                sum(case when receipt.readAt is not null then 1L else 0L end))
            from ChatMessageReceipt receipt
            where receipt.message.id in :messageIds
            group by receipt.message.id
            """)
    List<MessageReceiptCounts> findReceiptCounts(@Param("messageIds") Collection<UUID> messageIds);
}
