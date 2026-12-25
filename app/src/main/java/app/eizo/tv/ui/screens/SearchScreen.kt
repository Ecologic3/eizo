package app.eizo.tv.ui.screens

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eizo.tv.R
import app.eizo.tv.data.model.VideoItem
import app.eizo.tv.ui.SearchUiState
import app.eizo.tv.ui.components.TvPillButton
import app.eizo.tv.ui.components.VideoCard
import app.eizo.tv.ui.theme.EizoColors

@Composable
fun SearchScreen(
    state: SearchUiState,
    searchHistory: List<String>,
    progressMap: Map<String, Int>,
    onQueryChange: (String) -> Unit,
    onClearInput: () -> Unit,
    onSubmit: (String?) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onClearSearchHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val inputFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var inputFocused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { inputFocusRequester.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 22.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val fieldShape = RoundedCornerShape(999.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(fieldShape)
                    .background(if (inputFocused) EizoColors.BgSurfaceHigh else EizoColors.BgSurface)
                    .border(
                        width = if (inputFocused) 2.dp else 1.dp,
                        color = if (inputFocused) EizoColors.FocusRing else EizoColors.Divider,
                        shape = fieldShape,
                    )
                    .padding(horizontal = 18.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.nav_search),
                    tint = if (inputFocused) Color.White else EizoColors.TextSecondary,
                    modifier = Modifier.size(21.dp),
                )
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.weight(1f),
                ) {
                    if (state.query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            color = EizoColors.TextMuted,
                            fontSize = 16.sp,
                        )
                    }
                    BasicTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        cursorBrush = SolidColor(EizoColors.AccentRed),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                onSubmit(null)
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(inputFocusRequester)
                            .onFocusChanged { inputFocused = it.isFocused }
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (keyEvent.nativeKeyEvent.keyCode) {
                                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                                        keyboardController?.hide()
                                        focusManager.moveFocus(FocusDirection.Down)
                                        true
                                    }
                                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                        keyboardController?.hide()
                                        focusManager.moveFocus(FocusDirection.Right)
                                        true
                                    }
                                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                                        keyboardController?.hide()
                                        focusManager.moveFocus(FocusDirection.Left)
                                        true
                                    }
                                    AndroidKeyEvent.KEYCODE_SEARCH -> {
                                        keyboardController?.hide()
                                        onSubmit(null)
                                        true
                                    }
                                    else -> false
                                }
                            },
                    )
                }
            }

            TvPillButton(
                label = stringResource(R.string.nav_search),
                accent = true,
                onClick = {
                    keyboardController?.hide()
                    onSubmit(null)
                },
            )

            if (state.query.isNotEmpty()) {
                TvPillButton(
                    label = stringResource(R.string.action_clear),
                    onClick = onClearInput,
                )
            }
        }

        if (state.suggestions.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(state.suggestions) { suggestion ->
                    TvPillButton(
                        label = suggestion,
                        onClick = {
                            keyboardController?.hide()
                            onSubmit(suggestion)
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        when {
            state.isSearching -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = EizoColors.AccentRed,
                        modifier = Modifier.size(42.dp),
                    )
                }
            }

            state.results.isNotEmpty() -> {
                Text(
                    text = stringResource(R.string.search_results_count, state.results.size),
                    color = EizoColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 250.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 40.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.results, key = { it.videoId }) { item ->
                        val mergedProgress = maxOf(item.percentWatched, progressMap[item.videoId] ?: 0)
                        VideoCard(
                            item = item,
                            progressPercent = mergedProgress,
                            width = 264.dp,
                            onClick = { onVideoClick(item) },
                        )
                    }
                }
            }

            state.errorMessage != null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = state.errorMessage,
                        color = EizoColors.TextSecondary,
                        fontSize = 18.sp,
                    )
                }
            }

            searchHistory.isNotEmpty() -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.search_recent),
                        color = EizoColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TvPillButton(
                        label = stringResource(R.string.action_clear),
                        onClick = onClearSearchHistory,
                    )
                }
                Spacer(Modifier.height(14.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(searchHistory) { past ->
                        RecentQueryRow(
                            query = past,
                            onClick = {
                                keyboardController?.hide()
                                onSubmit(past)
                            },
                        )
                    }
                }
            }

            else -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.search_empty),
                        color = EizoColors.TextMuted,
                        fontSize = 18.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentQueryRow(
    query: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isFocused) EizoColors.BgSurfaceHigh else EizoColors.BgSurface)
            .then(
                if (isFocused) Modifier.border(2.dp, EizoColors.FocusRing, shape)
                else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = query,
            color = if (isFocused) Color.White else EizoColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
