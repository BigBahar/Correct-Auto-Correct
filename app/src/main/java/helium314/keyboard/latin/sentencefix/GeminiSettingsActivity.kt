// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.sentencefix

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.edit
import androidx.core.view.setPadding
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs

/**
 * Minimal, self-contained screen to paste a Google Gemini API key used by the optional
 * "Fix sentence" AI correction feature. Built programmatically so it has no dependency on the
 * app's Compose settings framework. Reachable both from the app launcher and by tapping the
 * "Fix sentence" keyboard button while no key is set.
 */
class GeminiSettingsActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = prefs()
        val dp = resources.displayMetrics.density

        fun pad(v: Int) = (v * dp).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad(20))
        }

        val title = TextView(this).apply {
            text = "AI Sentence Correction"
            textSize = 22f
        }
        val desc = TextView(this).apply {
            text = "Paste your Google Gemini API key to enable the AI \"Fix sentence\" button on the keyboard " +
                    "toolbar. It corrects whole Hebrew/English sentences. Leave empty to keep the keyboard fully " +
                    "offline. Get a free key at aistudio.google.com/app/apikey."
            textSize = 14f
            setPadding(0, pad(12), 0, pad(16))
        }

        // Tells the user at a glance whether the AI is actually doing anything, instead of the
        // keyboard quietly falling back to the offline dictionary.
        val savedKey = prefs.getString(Settings.PREF_GEMINI_API_KEY, "").orEmpty()
        val aiOn = prefs.getBoolean(Settings.PREF_GEMINI_AUTOCORRECT, true)
        val statusView = TextView(this).apply {
            textSize = 14f
            setPadding(0, 0, 0, pad(16))
            text = when {
                savedKey.isBlank() ->
                    "STATUS: AI is OFF — no API key saved.\nThe keyboard is using the built-in offline dictionary, " +
                    "which is why corrections look basic. Paste a key below and press Test."
                !aiOn -> "STATUS: AI is switched off below — using the offline dictionary."
                GeminiSuggestionEngine.lastError != null ->
                    "STATUS: AI is FAILING — ${GeminiSuggestionEngine.lastError}\nFalling back to the offline dictionary."
                else -> "STATUS: AI key saved. Press Test to confirm it works."
            }
        }

        val keyLabel = TextView(this).apply { text = "Gemini API key"; textSize = 13f }
        val keyInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            setText(prefs.getString(Settings.PREF_GEMINI_API_KEY, "") ?: "")
            hint = "AIza..."
        }

        val modelLabel = TextView(this).apply {
            text = "Model (optional)"; textSize = 13f
            setPadding(0, pad(12), 0, 0)
        }
        val modelInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setText(prefs.getString(Settings.PREF_GEMINI_MODEL, GeminiCorrector.DEFAULT_MODEL) ?: GeminiCorrector.DEFAULT_MODEL)
            hint = GeminiCorrector.DEFAULT_MODEL
        }

        val aiAutocorrectSwitch = CheckBox(this).apply {
            text = "Use AI for autocorrect and suggestions"
            isChecked = prefs.getBoolean(Settings.PREF_GEMINI_AUTOCORRECT, true)
            setPadding(0, pad(20), 0, 0)
        }
        val aiAutocorrectDesc = TextView(this).apply {
            text = "When on, Gemini replaces the built-in dictionary autocorrect and fills the " +
                    "suggestion bar as you type. Turn off to go back to the offline engine."
            textSize = 12f
        }

        val autoSentenceSwitch = CheckBox(this).apply {
            text = "Fix the whole sentence automatically"
            isChecked = prefs.getBoolean(Settings.PREF_GEMINI_AUTO_SENTENCE, true)
            setPadding(0, pad(16), 0, 0)
        }
        val autoSentenceDesc = TextView(this).apply {
            text = "When you finish a sentence with . ? or !, the AI corrects it as a whole — this is " +
                    "what fixes missing spaces between words, grammar, and words that are spelled " +
                    "right but wrong in context."
            textSize = 12f
        }

        val popupKeysSwitch = CheckBox(this).apply {
            text = "Popup keys on long press"
            isChecked = !prefs.getBoolean(Settings.PREF_DISABLE_POPUP_KEYS, false)
            setPadding(0, pad(16), 0, 0)
        }
        val popupKeysDesc = TextView(this).apply {
            text = "Hold a key and slide to reach extra characters. The small hint symbols printed " +
                    "on the keycaps are hidden separately (Preferences > Show hints)."
            textSize = 12f
        }

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, pad(20), 0, 0)
        }
        val testButton = Button(this).apply {
            text = "Test"
            setOnClickListener {
                val key = keyInput.text.toString().trim()
                val model = modelInput.text.toString().trim()
                if (key.isEmpty()) {
                    Toast.makeText(this@GeminiSettingsActivity, "Enter an API key first", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                isEnabled = false
                text = "Testing…"
                val ui = android.os.Handler(android.os.Looper.getMainLooper())
                Thread({
                    val result = GeminiSuggestionEngine.test(key, model)
                    ui.post {
                        isEnabled = true
                        text = "Test"
                        android.app.AlertDialog.Builder(this@GeminiSettingsActivity)
                            .setTitle("API key test")
                            .setMessage(result)
                            .setPositiveButton("OK", null)
                            .show()
                    }
                }, "GeminiKeyTest").start()
            }
        }
        val clearButton = Button(this).apply {
            text = "Clear"
            setOnClickListener {
                keyInput.setText("")
                prefs.edit { remove(Settings.PREF_GEMINI_API_KEY) }
                Toast.makeText(this@GeminiSettingsActivity, "API key cleared", Toast.LENGTH_SHORT).show()
            }
        }
        val saveButton = Button(this).apply {
            text = "Save"
            setOnClickListener {
                prefs.edit {
                    putString(Settings.PREF_GEMINI_API_KEY, keyInput.text.toString().trim())
                    putString(Settings.PREF_GEMINI_MODEL, modelInput.text.toString().trim())
                    putBoolean(Settings.PREF_GEMINI_AUTOCORRECT, aiAutocorrectSwitch.isChecked)
                    putBoolean(Settings.PREF_GEMINI_AUTO_SENTENCE, autoSentenceSwitch.isChecked)
                    putBoolean(Settings.PREF_DISABLE_POPUP_KEYS, !popupKeysSwitch.isChecked)
                }
                // cached suggestions belong to the old key/model
                GeminiSuggestionEngine.clear()
                Toast.makeText(this@GeminiSettingsActivity, "Saved", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
        buttonRow.addView(clearButton)
        buttonRow.addView(testButton)
        buttonRow.addView(saveButton)

        root.addView(title)
        root.addView(desc)
        root.addView(statusView)
        root.addView(keyLabel)
        root.addView(keyInput)
        root.addView(aiAutocorrectSwitch)
        root.addView(aiAutocorrectDesc)
        root.addView(autoSentenceSwitch)
        root.addView(autoSentenceDesc)
        root.addView(popupKeysSwitch)
        root.addView(popupKeysDesc)
        root.addView(modelLabel)
        root.addView(modelInput)
        root.addView(buttonRow)

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll as View)
    }
}
