package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class StreamWriteCardsTest {

    @Test
    fun ok_card_roundtrip_backup_marker() {
        val card = StreamWriteCards.okCardText("Применено (2 файл.)", "bak_1730000000000")
        assertTrue(card.startsWith("[SAF WRITE OK]"))
        assertTrue(card.contains("Применено (2 файл.)"))
        assertEquals("bak_1730000000000", StreamWriteCards.extractBackupId(card))
        assertTrue(StreamWriteCards.isOkCard(card))
        assertFalse(StreamWriteCards.isRejectedCard(card))
    }

    @Test
    fun ok_card_without_backup_id_has_no_marker() {
        val card = StreamWriteCards.okCardText("Применено", "")
        assertEquals("[SAF WRITE OK] Применено", card)
        assertNull(StreamWriteCards.extractBackupId(card))
        assertTrue(StreamWriteCards.isOkCard(card))
    }

    @Test
    fun plain_text_has_no_marker_and_no_card_flags() {
        val text = "обычное пользовательское сообщение про [backup:] и bak_123"
        assertNull(StreamWriteCards.extractBackupId(text))
        assertFalse(StreamWriteCards.isOkCard(text))
        assertFalse(StreamWriteCards.isRejectedCard(text))
        assertNull(StreamWriteCards.extractBackupId(""))
    }

    @Test
    fun rejected_card_detected() {
        val card = "[SAF WRITE REJECTED] Пользователь отклонил правки: a.kt"
        assertTrue(StreamWriteCards.isRejectedCard(card))
        assertFalse(StreamWriteCards.isOkCard(card))
        assertNull(StreamWriteCards.extractBackupId(card))
    }

    @Test
    fun extract_backup_id_takes_first_valid_marker() {
        val text = "текст [backup:bak_111] ещё [backup:bak_222]"
        assertEquals("bak_111", StreamWriteCards.extractBackupId(text))
    }
}
