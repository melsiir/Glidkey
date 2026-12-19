// Builds Android 11+ InlineSuggestionsRequest specs and manages isolated InlineContentView instances for password managers.
package com.example.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Size
import android.view.View
import android.view.inputmethod.InlineSuggestion
import android.view.inputmethod.InlineSuggestionsRequest
import android.view.inputmethod.InlineSuggestionsResponse
import android.widget.inline.InlineContentView
import android.widget.inline.InlinePresentationSpec
import androidx.annotation.RequiresApi
import androidx.autofill.inline.UiVersions
import androidx.autofill.inline.common.ImageViewStyle
import androidx.autofill.inline.common.TextViewStyle
import androidx.autofill.inline.common.ViewStyle
import androidx.autofill.inline.v1.InlineSuggestionUi
import com.example.R
import com.example.keyboard.theme.KeyboardThemeSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor
import kotlin.math.roundToInt

/**
 * Coordinates Android inline autofill suggestions (Google Password Manager, Bitwarden, etc.).
 * Suggestion contents remain isolated inside system-rendered [InlineContentView] surfaces;
 * the IME never reads or stores credentials, usernames, or card data.
 */
class InlineAutofillManager(
  private val context: Context,
  private val mainExecutor: Executor,
) {
  private val _suggestionViews = MutableStateFlow<List<View>>(emptyList())
  val suggestionViews: StateFlow<List<View>> = _suggestionViews.asStateFlow()

  private var activeToken: Long = 0L

  @SuppressLint("RestrictedApi")
  @RequiresApi(Build.VERSION_CODES.R)
  fun createRequest(
    theme: KeyboardThemeSpec,
    uiExtras: Bundle,
    maxCount: Int = MAX_INLINE_SUGGESTIONS,
  ): InlineSuggestionsRequest {
    val density = context.resources.displayMetrics.density
    val minWidthPx = (MIN_CHIP_WIDTH_DP * density).roundToInt()
    val maxWidthPx = (MAX_CHIP_WIDTH_DP * density).roundToInt()
    val minHeightPx = (MIN_CHIP_HEIGHT_DP * density).roundToInt()
    val maxHeightPx = (MAX_CHIP_HEIGHT_DP * density).roundToInt()

    val chipDrawableRes =
      if (theme.isDark) R.drawable.bg_autofill_chip_dark
      else R.drawable.bg_autofill_chip_light
    val chipBgIcon = Icon.createWithResource(context, chipDrawableRes)

    val titleColor = theme.keyTextColor.toInt()
    val subtitleBase = theme.specialKeyTextColor.toInt()
    val subtitleColor =
      Color.argb(
        185,
        Color.red(subtitleBase),
        Color.green(subtitleBase),
        Color.blue(subtitleBase),
      )

    val padHPx = (10f * density).roundToInt()
    val padVPx = (4f * density).roundToInt()
    val iconSizePx = (18f * density).roundToInt()
    val iconEndMarginPx = (6f * density).roundToInt()

    val chipStyle =
      ViewStyle.Builder()
        .setBackground(chipBgIcon)
        .setPadding(padHPx, padVPx, padHPx, padVPx)
        .build()

    val styleBundle =
      UiVersions.newStylesBuilder()
        .addStyle(
          InlineSuggestionUi.newStyleBuilder()
            .setSingleIconChipStyle(chipStyle)
            .setChipStyle(chipStyle)
            .setStartIconStyle(
              ImageViewStyle.Builder()
                .setLayoutMargin(0, 0, iconEndMarginPx, 0)
                .setMaxWidth(iconSizePx)
                .setMaxHeight(iconSizePx)
                .build()
            )
            .setTitleStyle(
              TextViewStyle.Builder()
                .setTextColor(titleColor)
                .setTextSize(13.5f)
                .build()
            )
            .setSubtitleStyle(
              TextViewStyle.Builder()
                .setTextColor(subtitleColor)
                .setTextSize(11.5f)
                .build()
            )
            .setEndIconStyle(
              ImageViewStyle.Builder()
                .setMaxWidth(iconSizePx)
                .setMaxHeight(iconSizePx)
                .build()
            )
            .build()
        )
        .build()

    val spec =
      InlinePresentationSpec.Builder(
        Size(minWidthPx, minHeightPx),
        Size(maxWidthPx, maxHeightPx),
      )
        .setStyle(styleBundle)
        .build()

    return InlineSuggestionsRequest.Builder(listOf(spec))
      .setMaxSuggestionCount(maxCount)
      .setExtras(uiExtras)
      .build()
  }

  @RequiresApi(Build.VERSION_CODES.R)
  fun handleResponse(response: InlineSuggestionsResponse): Boolean {
    val suggestions = response.inlineSuggestions
    if (suggestions.isEmpty()) {
      clear()
      return true
    }

    val token = ++activeToken
    val density = context.resources.displayMetrics.density
    val inflateSize =
      Size(
        ViewGroupLayoutWrapContent,
        (MAX_CHIP_HEIGHT_DP * density).roundToInt(),
      )

    val orderedResults = arrayOfNulls<InlineContentView>(suggestions.size)
    var remaining = suggestions.size

    suggestions.forEachIndexed { index, suggestion: InlineSuggestion ->
      runCatching {
        suggestion.inflate(context, inflateSize, mainExecutor) { contentView ->
          if (token != activeToken) return@inflate
          if (contentView != null) {
            contentView.setZOrderedOnTop(true)
            orderedResults[index] = contentView
          }
          remaining--
          if (remaining <= 0) {
            _suggestionViews.value = orderedResults.filterNotNull()
          }
        }
      }.onFailure {
        if (token != activeToken) return@onFailure
        remaining--
        if (remaining <= 0) {
          _suggestionViews.value = orderedResults.filterNotNull()
        }
      }
    }
    return true
  }

  fun clear() {
    activeToken++
    if (_suggestionViews.value.isNotEmpty()) {
      _suggestionViews.value = emptyList()
    }
  }

  companion object {
    const val MAX_INLINE_SUGGESTIONS = 4
    private const val MIN_CHIP_WIDTH_DP = 56f
    private const val MAX_CHIP_WIDTH_DP = 240f
    private const val MIN_CHIP_HEIGHT_DP = 30f
    private const val MAX_CHIP_HEIGHT_DP = 34f
    private const val ViewGroupLayoutWrapContent = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
  }
}
