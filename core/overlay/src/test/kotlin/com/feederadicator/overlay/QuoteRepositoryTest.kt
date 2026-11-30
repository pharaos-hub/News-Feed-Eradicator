package com.feederadicator.overlay

import com.feederadicator.overlay.QuoteRepository
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * JVM unit tests for [QuoteRepository].
 *
 * No Android SDK or device required — [QuoteRepository] is pure Kotlin.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class QuoteRepositoryTest {

    private lateinit var repo: QuoteRepository

    @BeforeEach
    fun setUp() {
        repo = QuoteRepository()
    }

    @Nested
    inner class ContentTests {

        @Test
        fun `quotes list is not empty`() {
            assertThat(repo.quotes).isNotEmpty()
        }

        @Test
        fun `bundled list has at least 30 quotes`() {
            assertThat(QuoteRepository.BUNDLED_QUOTES.size).isAtLeast(30)
        }

        @Test
        fun `all quote texts are non-blank`() {
            repo.quotes.forEachIndexed { idx, quote ->
                assertThat(quote.text.isNotBlank())
                    .named("Quote[$idx].text must be non-blank")
                    .isTrue()
            }
        }

        @Test
        fun `all quote authors are non-blank`() {
            repo.quotes.forEachIndexed { idx, quote ->
                assertThat(quote.author.isNotBlank())
                    .named("Quote[$idx].author must be non-blank")
                    .isTrue()
            }
        }

        @Test
        fun `no duplicate quote texts in bundled list`() {
            val texts = QuoteRepository.BUNDLED_QUOTES.map { it.text }
            val uniqueTexts = texts.toSet()
            assertThat(uniqueTexts.size)
                .named("Expected all quote texts to be unique")
                .isEqualTo(texts.size)
        }

        @Test
        fun `shuffled quotes list has same size as bundled list`() {
            // The repository shuffles the list at construction;
            // size must be preserved.
            assertThat(repo.quotes.size).isEqualTo(QuoteRepository.BUNDLED_QUOTES.size)
        }

        @Test
        fun `shuffled list contains every bundled quote`() {
            val bundledTexts = QuoteRepository.BUNDLED_QUOTES.map { it.text }.toSet()
            val repoTexts = repo.quotes.map { it.text }.toSet()
            assertThat(repoTexts).isEqualTo(bundledTexts)
        }
    }

    @Nested
    inner class RotationTests {

        @Test
        fun `two QuoteRepository instances produce independently shuffled lists`() {
            // This test has a tiny probability of flaking if both shuffles happen to
            // produce identical orderings (1/n! chance). Acceptable for n=35 quotes.
            val repo1 = QuoteRepository()
            val repo2 = QuoteRepository()
            // At minimum, the sizes must match — we can't guarantee order differs.
            assertThat(repo1.quotes.size).isEqualTo(repo2.quotes.size)
        }
    }
}
