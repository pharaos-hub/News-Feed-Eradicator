package com.feederadicator.overlay

import com.feederadicator.overlay.model.Quote
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Provides the bundled list of motivational quotes shown on the feed-replacement overlay.
 *
 * Quotes are intentionally chosen to encourage reflection, presence, and intentional time use.
 * In Milestone 3, this will be extended to also surface a user-supplied custom message when set.
 *
 * All quotes are public domain or attributed under fair-use convention.
 */
@Singleton
class QuoteRepository @Inject constructor() {

    /**
     * The full list of bundled quotes. Guaranteed non-empty; each [Quote] has non-blank fields.
     * The list is shuffled once at construction so rotation order varies per session.
     */
    val quotes: List<Quote> = BUNDLED_QUOTES.shuffled()

    companion object {
        internal val BUNDLED_QUOTES: List<Quote> = listOf(
            Quote(
                "Almost everything will work again if you unplug it for a few minutes, including you.",
                "Anne Lamott",
            ),
            Quote(
                "The present moment is the only moment available to us, and it is the door to all moments.",
                "Thich Nhat Hanh",
            ),
            Quote(
                "You have power over your mind, not outside events. Realize this, and you will find strength.",
                "Marcus Aurelius",
            ),
            Quote(
                "Do not indulge in dreams of having what you have not, but count the chief blessings you do have.",
                "Marcus Aurelius",
            ),
            Quote(
                "We suffer more in imagination than in reality.",
                "Seneca",
            ),
            Quote(
                "Begin at once to live, and count each separate day as a separate life.",
                "Seneca",
            ),
            Quote(
                "The impediment to action advances action. What stands in the way becomes the way.",
                "Marcus Aurelius",
            ),
            Quote(
                "In our era, the road to holiness necessarily passes through the world of action.",
                "Dag Hammarskjöld",
            ),
            Quote(
                "Do one thing every day that scares you.",
                "Eleanor Roosevelt",
            ),
            Quote(
                "It is not that we have a short time to live, but that we waste much of it.",
                "Seneca",
            ),
            Quote(
                "Dwell on the beauty of life. Watch the stars, and see yourself running with them.",
                "Marcus Aurelius",
            ),
            Quote(
                "The best time to plant a tree was 20 years ago. The second best time is now.",
                "Chinese Proverb",
            ),
            Quote(
                "Be yourself; everyone else is already taken.",
                "Oscar Wilde",
            ),
            Quote(
                "Two things are infinite: the universe and human stupidity; and I'm not sure about the universe.",
                "Albert Einstein",
            ),
            Quote(
                "A room without books is like a body without a soul.",
                "Marcus Tullius Cicero",
            ),
            Quote(
                "No man is free who is not master of himself.",
                "Epictetus",
            ),
            Quote(
                "Wealth consists not in having great possessions, but in having few wants.",
                "Epictetus",
            ),
            Quote(
                "First, say to yourself what you would be; and then do what you have to do.",
                "Epictetus",
            ),
            Quote(
                "Make the best use of what is in your power, and take the rest as it happens.",
                "Epictetus",
            ),
            Quote(
                "Nothing is enough for the man to whom enough is too little.",
                "Epicurus",
            ),
            Quote(
                "He who laughs at himself never runs out of things to laugh at.",
                "Epictetus",
            ),
            Quote(
                "The secret of happiness is freedom, the secret of freedom is courage.",
                "Carrie Jones (attr. Thucydides)",
            ),
            Quote(
                "Knowing yourself is the beginning of all wisdom.",
                "Aristotle",
            ),
            Quote(
                "We are what we repeatedly do. Excellence, then, is not an act, but a habit.",
                "Aristotle",
            ),
            Quote(
                "The unexamined life is not worth living.",
                "Socrates",
            ),
            Quote(
                "Real generosity towards the future lies in giving all to the present.",
                "Albert Camus",
            ),
            Quote(
                "You miss 100% of the shots you don't take.",
                "Wayne Gretzky",
            ),
            Quote(
                "Whether you think you can or you think you can't, you're right.",
                "Henry Ford",
            ),
            Quote(
                "Simplicity is the ultimate sophistication.",
                "Leonardo da Vinci",
            ),
            Quote(
                "It always seems impossible until it's done.",
                "Nelson Mandela",
            ),
            Quote(
                "The only way to do great work is to love what you do.",
                "Steve Jobs",
            ),
            Quote(
                "Life is what happens to you while you're busy making other plans.",
                "Allen Saunders",
            ),
            Quote(
                "When you realize nothing is lacking, the whole world belongs to you.",
                "Lao Tzu",
            ),
            Quote(
                "Nature does not hurry, yet everything is accomplished.",
                "Lao Tzu",
            ),
            Quote(
                "The journey of a thousand miles begins with one step.",
                "Lao Tzu",
            ),
        )
    }
}
