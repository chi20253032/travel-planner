package com.example.core.uikit

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType

/** The keyboard a phone opens for a field: for an amount the one with the big digits, not the one for Japanese. */
val NumberKeys = KeyboardOptions(keyboardType = KeyboardType.Number)
val DecimalKeys = KeyboardOptions(keyboardType = KeyboardType.Decimal)

/** For a code of capital letters and digits, which no dictionary has to correct. */
val CodeKeys = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii)

/** For a key: the keyboard neither suggests nor remembers it. */
val SecretKeys = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password)

/** For something pasted: a link or the code of a trip. */
val LinkKeys = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri)

/** With a magnifying glass where the return key is. */
val SearchKeys = KeyboardOptions(imeAction = ImeAction.Search)

/** With an arrow where the return key is. */
val SendKeys = KeyboardOptions(imeAction = ImeAction.Send)
