package com.chimilo.chat.dto;

import java.util.UUID;

public record MessageReceiptCounts(
        UUID messageId, long recipientCount, long deliveredCount, long readCount) {
}
