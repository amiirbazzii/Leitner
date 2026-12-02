package com.example.model

object SampleFlashcards {
    val demoDeck: List<Flashcard> = listOf(
        Flashcard(
            id = 1L,
            word = "Ephemeral",
            explanation = "گذرا، زودگذر و ناپایدار — چیزی که فقط برای مدت بسیار کوتاهی دوام می‌آورد.\n\nExample: Autumn sunsets are brief and ephemeral, fading within minutes.",
            boxLevel = 1,
        ),
        Flashcard(
            id = 2L,
            word = "Resilient",
            explanation = "تاب‌آور و انعطاف‌پذیر در برابر سختی‌ها؛ کسی یا سیستمی که پس از فشار یا شکست به سرعت بازیابی می‌شود.\n\nدر مهندسی نرم‌افزار، یک سیستم resilient حتی هنگام خطای شبکه پایدار می‌ماند.",
            boxLevel = 2,
        ),
        Flashcard(
            id = 3L,
            word = "Ubiquitous",
            explanation = "همه‌جا حاضر و فراگیر — به چیزی اشاره دارد که گویی در همه مکان‌ها به صورت هم‌زمان دیده می‌شود.\n\nExample: Smartphones have become ubiquitous in daily communication.",
            boxLevel = 1,
        ),
        Flashcard(
            id = 4L,
            word = "Pragmatic",
            explanation = "عمل‌گرا و واقع‌بین؛ تصمیم‌گیری بر اساس نتایج عملی به جای نظریه‌های صرفاً ایده‌آل‌گرایانه.\n\nمتضاد رایج: Idealistic (آرمان‌گرا)",
            boxLevel = 3,
        ),
        Flashcard(
            id = 5L,
            word = "Serendipity",
            explanation = "یافتن اتفاقیِ چیزی ارزشمند، الهام‌بخش یا خوشایند بدون آنکه از پیش به دنبالش بوده باشید.\n\nExample: Meeting a future co-founder at a quiet bookshop was pure serendipity.",
            boxLevel = 1,
        ),
        Flashcard(
            id = 6L,
            word = "Meticulous",
            explanation = "بسیار دقیق، موشکافانه و حساس نسبت به کوچک‌ترین جزئیات در اجرا و طراحی.\n\nکاربرد رایج در توصیف کیفیت (craftsmanship): یک طراح meticulous روی تایپوگرافی، فاصله‌گذاری و فیزیک انیمیشن‌ها وسواس مثبت دارد.\n\nExample: She kept meticulous notes throughout the research phase so every assumption could be verified later.",
            boxLevel = 2,
        ),
    )
}
