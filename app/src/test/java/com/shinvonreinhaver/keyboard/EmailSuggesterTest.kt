package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.suggest.EmailSuggester
import com.shinvonreinhaver.keyboard.suggest.SavedEmail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailSuggesterTest {
    private val s = EmailSuggester()
    private val saved = listOf(
        SavedEmail("budi@gmail.com", 1),
        SavedEmail("shin.von@gmail.com", 5),
        SavedEmail("shinvon99@yahoo.com", 2)
    )

    @Test fun prefixShowsFullSavedAccountsByUsage() {
        assertEquals(listOf("shin.von@gmail.com", "shinvon99@yahoo.com"), s.suggest("sh", saved, true))
    }

    @Test fun matchesSegmentOfLocalPart() {
        assertEquals(listOf("shin.von@gmail.com"), s.suggest("von", saved, false))
    }

    @Test fun caseInsensitive() {
        assertEquals(listOf("shin.von@gmail.com", "shinvon99@yahoo.com"), s.suggest("SH", saved, true))
    }

    @Test fun atSignCompletesDomains() {
        assertEquals(
            listOf("shin@gmail.com", "shin@yahoo.com", "shin@outlook.com"),
            s.suggest("shin@", saved, true)
        )
    }

    @Test fun partialDomainFilters() {
        assertEquals(listOf("shin@yahoo.com", "shin@yahoo.co.id"), s.suggest("shin@y", saved, true))
    }

    @Test fun savedAddressWithAtComesFirst() {
        assertEquals("shin.von@gmail.com", s.suggest("shin.von@", saved, true).first())
    }

    @Test fun emptyTokenInEmailFieldShowsTopAccounts() {
        assertEquals(
            listOf("shin.von@gmail.com", "shinvon99@yahoo.com", "budi@gmail.com"),
            s.suggest("", saved, true)
        )
    }

    @Test fun emptyTokenOutsideEmailFieldShowsNothing() {
        assertTrue(s.suggest("", saved, false).isEmpty())
    }

    @Test fun unknownPrefixInEmailFieldOffersDefaultDomain() {
        assertEquals(listOf("zz@gmail.com"), s.suggest("zz", saved, true))
    }

    @Test fun unknownPrefixOutsideEmailFieldOffersNothing() {
        assertTrue(s.suggest("zz", saved, false).isEmpty())
    }

    @Test fun validation() {
        assertTrue(EmailSuggester.isValid("a.b+c@mail.example.co.id"))
        assertFalse(EmailSuggester.isValid("abc@"))
        assertFalse(EmailSuggester.isValid("abc@gmail"))
        assertFalse(EmailSuggester.isValid("a b@gmail.com"))
    }
}
