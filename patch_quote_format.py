from pathlib import Path

root = Path("app/src/main/java/com/contoh/kumpulanpantun")

changes = {
    "adapter/TampilAdapter.kt": [
        ("import com.contoh.kumpulanpantun.model.QuoteSearchItem\n",
         "import com.contoh.kumpulanpantun.model.QuoteSearchItem\nimport com.contoh.kumpulanpantun.utils.QuoteTextFormatter\n"),
        ("binding.tvTampilText.text = item.item.text",
         "QuoteTextFormatter.applyTo(binding.tvTampilText, item.item.text)")
    ],
    "adapter/FavoriteAdapter.kt": [
        ("import com.contoh.kumpulanpantun.model.FavoriteItem\n",
         "import com.contoh.kumpulanpantun.model.FavoriteItem\nimport com.contoh.kumpulanpantun.utils.QuoteTextFormatter\n"),
        ("binding.tvFavText.text = item.text",
         "QuoteTextFormatter.applyTo(binding.tvFavText, item.text)")
    ],
    "adapter/CustomQuoteAdapter.kt": [
        ("import com.contoh.kumpulanpantun.model.CustomQuote\n",
         "import com.contoh.kumpulanpantun.model.CustomQuote\nimport com.contoh.kumpulanpantun.utils.QuoteTextFormatter\n"),
        ("binding.tvCustomText.text = item.text",
         "QuoteTextFormatter.applyTo(binding.tvCustomText, item.text)")
    ],
    "adapter/QuoteSearchAdapter.kt": [
        ("import com.contoh.kumpulanpantun.model.QuoteSearchItem\n",
         "import com.contoh.kumpulanpantun.model.QuoteSearchItem\nimport com.contoh.kumpulanpantun.utils.QuoteTextFormatter\n"),
        ("binding.tvSearchQuoteText.text = entry.item.text",
         "QuoteTextFormatter.applyTo(binding.tvSearchQuoteText, entry.item.text)")
    ],
    "ui/HomeFragment.kt": [
        ("import com.contoh.kumpulanpantun.utils.QuoteRandomizer\n",
         "import com.contoh.kumpulanpantun.utils.QuoteRandomizer\nimport com.contoh.kumpulanpantun.utils.QuoteTextFormatter\n"),
        ("binding.tvQuoteText.text = item.text",
         "QuoteTextFormatter.applyTo(binding.tvQuoteText, item.text)")
    ],
    "ui/TampilFragment.kt": [
        ("import com.contoh.kumpulanpantun.utils.ShareCopyHelper\n",
         "import com.contoh.kumpulanpantun.utils.ShareCopyHelper\nimport com.contoh.kumpulanpantun.utils.QuoteTextFormatter\n"),
        ("binding.tvDailyQuoteText.text = dailyQuote.item.text",
         "QuoteTextFormatter.applyTo(binding.tvDailyQuoteText, dailyQuote.item.text)"),
        ("text = entry.item.text\n            setTextSize(",
         "QuoteTextFormatter.applyTo(this, entry.item.text)\n            setTextSize(")
    ],
    "notifications/DailyQuoteNotificationHelper.kt": [
        ("import com.contoh.kumpulanpantun.preferences.AppPreferences\n",
         "import com.contoh.kumpulanpantun.preferences.AppPreferences\nimport com.contoh.kumpulanpantun.utils.QuoteTextFormatter\n"),
        (".setContentText(dailyQuote.item.text)",
         ".setContentText(QuoteTextFormatter.format(dailyQuote.item.text))"),
        (".bigText(dailyQuote.item.text)",
         ".bigText(QuoteTextFormatter.format(dailyQuote.item.text))")
    ],
    "widget/DailyQuoteWidgetProvider.kt": [
        ("import com.contoh.kumpulanpantun.data.ContentRepository\n",
         "import com.contoh.kumpulanpantun.data.ContentRepository\nimport com.contoh.kumpulanpantun.utils.QuoteTextFormatter\n"),
        ("setTextViewText(R.id.tvWidgetQuoteText, dailyQuote.item.text)",
         "setTextViewText(R.id.tvWidgetQuoteText, QuoteTextFormatter.format(dailyQuote.item.text))")
    ]
}

errors = []
updates = []

for relative, replacements in changes.items():
    path = root / relative
    content = path.read_text()
    original = content

    for old, new in replacements:
        count = content.count(old)
        expected = 2 if relative == "ui/HomeFragment.kt" and old == "binding.tvQuoteText.text = item.text" else 1

        if count != expected:
            errors.append(f"{relative}: target ditemukan {count} kali, seharusnya {expected}: {old.strip()}")
        else:
            content = content.replace(old, new)

    if content != original:
        updates.append((path, content))

renderer = root / "utils/QuoteImageRenderer.kt"
renderer_content = renderer.read_text()
renderer_old_import = "import com.contoh.kumpulanpantun.model.CardTheme\n"
renderer_new_import = renderer_old_import + "import com.contoh.kumpulanpantun.utils.QuoteTextFormatter\n"
renderer_old_width = "        val width = aspectRatio.width\n"
renderer_new_width = "        val displayQuoteText = QuoteTextFormatter.format(quoteText)\n        val width = aspectRatio.width\n"
renderer_old_layout = """            val layoutBuilder = StaticLayout.Builder.obtain(
                quoteText,
                0,
                quoteText.length,
"""
renderer_new_layout = """            val layoutBuilder = StaticLayout.Builder.obtain(
                displayQuoteText,
                0,
                displayQuoteText.length,
"""

for old, new, label in [
    (renderer_old_import, renderer_new_import, "import renderer"),
    (renderer_old_width, renderer_new_width, "awal renderBitmap"),
    (renderer_old_layout, renderer_new_layout, "StaticLayout renderer")
]:
    if renderer_content.count(old) != 1:
        errors.append(f"QuoteImageRenderer.kt: {label} tidak cocok.")
    else:
        renderer_content = renderer_content.replace(old, new)

if renderer_content != renderer.read_text():
    updates.append((renderer, renderer_content))

widget_layout = Path("app/src/main/res/layout/widget_daily_quote.xml")
widget_content = widget_layout.read_text()
old_widget = '        android:textSize="13sp"\n'
new_widget = old_widget + '        android:textStyle="bold"\n'

if widget_content.count(old_widget) != 1:
    errors.append("widget_daily_quote.xml: atribut textSize tidak cocok.")
else:
    updates.append((widget_layout, widget_content.replace(old_widget, new_widget)))

if errors:
    print("PATCH DIBATALKAN. Tidak ada file yang diubah.")
    for error in errors:
        print("-", error)
    raise SystemExit(1)

for path, content in updates:
    path.write_text(content)

print("PATCH BERHASIL.")
print("Jumlah file diperbarui:", len(updates))
for path, _ in updates:
    print("-", path)
