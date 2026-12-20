package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.*
import com.example.ui.theme.AllTableFinishes
import com.example.ui.theme.EmeraldBaizeTable
import com.example.ui.theme.ParlorClassicsTheme
import com.example.viewmodel.ParlorTab
import com.example.viewmodel.ParlorViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ParlorClassicsApp()
        }
    }
}

private data class ParlorNavItem(
    val tab: ParlorTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val parlorNavItems = listOf(
    ParlorNavItem(ParlorTab.PARLOR, R.string.tab_parlor, Icons.Rounded.Casino, Icons.Outlined.Casino),
    ParlorNavItem(ParlorTab.RIVALS, R.string.tab_rivals, Icons.Rounded.Face, Icons.Outlined.Face),
    ParlorNavItem(ParlorTab.RULEBOOK, R.string.tab_rules, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    ParlorNavItem(ParlorTab.TABLE, R.string.tab_settings, Icons.Rounded.Tune, Icons.Outlined.Tune)
)

@Composable
fun ParlorClassicsApp(
    viewModel: ParlorViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val finish = AllTableFinishes.find { it.id == uiState.settings.tableFinishId } ?: EmeraldBaizeTable
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onAppForegroundChanged(true)
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppForegroundChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    ParlorClassicsTheme(
        darkTheme = uiState.settings.darkParlorMode,
        tableFinish = finish
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            AnimatedContent(
                targetState = uiState.activeTable != null,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "parlor_root_transition"
            ) { inGame ->
                val table = uiState.activeTable
                if (inGame && table != null) {
                    ActiveGameTableScreen(
                        uiState = uiState,
                        activeTable = table,
                        viewModel = viewModel
                    )
                } else {
                    ParlorHallScaffold(
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@Composable
private fun ParlorHallScaffold(
    viewModel: ParlorViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        if (useNavRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(Modifier.height(12.dp))
                    parlorNavItems.forEach { item ->
                        val selected = uiState.selectedTab == item.tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(item.tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = stringResource(item.labelRes)
                                )
                            },
                            label = { Text(stringResource(item.labelRes)) },
                            modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}")
                        )
                    }
                }
                ParlorTabBody(
                    viewModel = viewModel,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            // Bottom menu slides away while scrolling down and returns on scroll up.
            val density = LocalDensity.current
            var navBarVisible by remember { mutableStateOf(true) }
            var navBarHeightPx by remember { mutableIntStateOf(0) }
            val hideOnScroll = remember {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        when {
                            available.y < -NAV_SCROLL_THRESHOLD_PX -> navBarVisible = false
                            available.y > NAV_SCROLL_THRESHOLD_PX -> navBarVisible = true
                        }
                        return Offset.Zero
                    }
                }
            }
            // Always bring the menu back when switching tabs
            LaunchedEffect(uiState.selectedTab) { navBarVisible = true }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(hideOnScroll)
            ) {
                ParlorTabBody(
                    viewModel = viewModel,
                    bottomContentPadding = with(density) { navBarHeightPx.toDp() },
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        )
                )

                AnimatedVisibility(
                    visible = navBarVisible,
                    enter = slideInVertically(animationSpec = tween(220)) { it },
                    exit = slideOutVertically(animationSpec = tween(220)) { it },
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.onSizeChanged { if (it.height > 0) navBarHeightPx = it.height }
                    ) {
                        parlorNavItems.forEach { item ->
                            val selected = uiState.selectedTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val NAV_SCROLL_THRESHOLD_PX = 4f

@Composable
private fun ParlorTabBody(
    viewModel: ParlorViewModel,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 0.dp
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AnimatedContent(
        targetState = uiState.selectedTab,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        modifier = modifier,
        label = "parlor_tab_transition"
    ) { tab ->
        when (tab) {
            ParlorTab.PARLOR -> ParlorCabinetScreen(
                uiState = uiState,
                onPlayGame = { viewModel.startGame(it) },
                onSelectHost = { viewModel.setSelectedRival(it) },
                onTopUpChips = { viewModel.topUpParlorChips() },
                bottomContentPadding = bottomContentPadding
            )
            ParlorTab.RIVALS -> RivalsGalleryScreen(
                uiState = uiState,
                onSelectRival = { viewModel.setSelectedRival(it) },
                onChallengeRival = { rival, game ->
                    viewModel.setSelectedRival(rival)
                    viewModel.startGame(game)
                },
                bottomContentPadding = bottomContentPadding
            )
            ParlorTab.RULEBOOK -> RulebookLibraryScreen(
                selectedGame = uiState.selectedRulebookGame,
                onSelectGame = { viewModel.selectRulebookGame(it) },
                onPlayGame = { viewModel.startGame(it) },
                bottomContentPadding = bottomContentPadding
            )
            ParlorTab.TABLE -> TableSettingsScreen(
                uiState = uiState,
                onToggleDarkMode = { viewModel.setDarkParlorMode(it) },
                onSelectFinish = { viewModel.setTableFinish(it) },
                onToggleHaptics = { viewModel.setHapticsEnabled(it) },
                onToggleSfx = { viewModel.setSfxEnabled(it) },
                onToggleMusic = { viewModel.setMusicEnabled(it) },
                onSelectMusicTrack = { viewModel.setMusicTrack(it) },
                onChangeMusicVolume = { viewModel.setMusicVolume(it) },
                onToggleFourColorDeck = { viewModel.setFourColorDeck(it) },
                onToggleBanter = { viewModel.setShowBanter(it) },
                onTopUpChips = { viewModel.topUpParlorChips() },
                bottomContentPadding = bottomContentPadding
            )
        }
    }
}
