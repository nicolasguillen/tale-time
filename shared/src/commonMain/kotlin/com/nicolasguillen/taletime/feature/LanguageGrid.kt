package com.nicolasguillen.taletime.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nicolasguillen.taletime.designsystem.ChoiceTile
import com.nicolasguillen.taletime.designsystem.Tale
import com.nicolasguillen.taletime.domain.Language

/**
 * Every language Tale Time speaks, two to a row, each with its flag and in its own words, so a grown-up finds theirs
 * whatever the app speaks now: in the parents area, and bigger ([big]) at the first launch (feature/welcome). The
 * tiles of a row are as tall as the tallest ("Deutsch (Schweiz)" takes two lines on a phone).
 */
@Composable
fun LanguageGrid(
    selected: Language?,
    onPick: (Language) -> Unit,
    modifier: Modifier = Modifier,
    big: Boolean = false,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (row in Language.entries.chunked(2)) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (language in row) {
                    ChoiceTile(language == selected, { onPick(language) }, Modifier.weight(1f).fillMaxHeight()) { color ->
                        Column(
                            Modifier.padding(horizontal = 8.dp, vertical = if (big) 16.dp else 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (big) 8.dp else 4.dp),
                        ) {
                            // The name says it to a screen reader; the flag is only for the eyes.
                            Text(
                                language.flag,
                                style = Tale.type.label.copy(fontSize = if (big) 48.sp else 28.sp),
                                modifier = Modifier.clearAndSetSemantics {},
                            )
                            Text(language.nativeName, style = Tale.type.label, color = color, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}
