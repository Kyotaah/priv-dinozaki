package com.kyotaah.drizaki.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.service.quicksettings.TileService
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyotaah.drizaki.R
import com.kyotaah.drizaki.core.LangScope
import com.kyotaah.drizaki.core.tr
import com.kyotaah.drizaki.data.NewFeature
import com.kyotaah.drizaki.data.SettingsRepo
import com.kyotaah.drizaki.data.LauncherVisibility
import com.kyotaah.drizaki.ui.screens.AnimScreen
import com.kyotaah.drizaki.ui.screens.ActivityManagerScreen
import com.kyotaah.drizaki.ui.screens.ReliabilityScreen
import com.kyotaah.drizaki.ui.screens.SearchScreen
import com.kyotaah.drizaki.ui.screens.AppInfoScreen
import com.kyotaah.drizaki.ui.screens.BannersScreen
import com.kyotaah.drizaki.ui.screens.BanksScreen
import com.kyotaah.drizaki.ui.screens.BehaviorScreen
import com.kyotaah.drizaki.ui.screens.CapsuleScreen
import com.kyotaah.drizaki.ui.screens.CardsScreen
import com.kyotaah.drizaki.ui.screens.ColorsScreen
import com.kyotaah.drizaki.ui.screens.DiagScreen
import com.kyotaah.drizaki.ui.screens.DeviceInsightsScreen
import com.kyotaah.drizaki.ui.screens.EffectsScreen
import com.kyotaah.drizaki.ui.screens.EventsScreen
import com.kyotaah.drizaki.ui.screens.FeaturesScreen
import com.kyotaah.drizaki.ui.screens.GesturesScreen
import com.kyotaah.drizaki.ui.screens.HomeScreen
import com.kyotaah.drizaki.ui.screens.IdeaScreen
import com.kyotaah.drizaki.ui.screens.InstructionScreen
import com.kyotaah.drizaki.ui.screens.KeepAliveScreen
import com.kyotaah.drizaki.ui.screens.LookScreen
import com.kyotaah.drizaki.ui.screens.LyricsScreen
import com.kyotaah.drizaki.ui.screens.LauncherScreen
import com.kyotaah.drizaki.ui.screens.NotificationsScreen
import com.kyotaah.drizaki.ui.screens.NotifAppsScreen
import com.kyotaah.drizaki.ui.screens.NotifDiagScreen
import com.kyotaah.drizaki.ui.screens.FontScreen
import com.kyotaah.drizaki.ui.screens.PayDiagScreen
import com.kyotaah.drizaki.ui.screens.PlayerAppearanceScreen
import com.kyotaah.drizaki.ui.screens.PermissionsScreen
import com.kyotaah.drizaki.ui.screens.SizeScreen
import com.kyotaah.drizaki.ui.screens.TestsScreen
import com.kyotaah.drizaki.ui.setup.SetupScreen
import com.kyotaah.drizaki.service.KeepAliveService
import com.kyotaah.drizaki.update.UpdateChecker

enum class Screen {
    CARDS, EVENTS, GESTURES, LYRICS, SIZE, COLORS, PLAYER_LOOK, PLAYER_CAPSULE, INSTRUCTION, ABOUT, DIAG, LOOK, ANIM, EFFECTS, BANNERS,
    PERMISSIONS, TESTS, NOTIFICATIONS, BEHAVIOR, PAYDIAG, KEEPALIVE, BANKS, NOTIF_APPS, NOTIF_DIAG, FONT, EXTRAS, SEARCH, LAUNCHER, DEVICE,
    ACTIVITY_MANAGER, RELIABILITY, VIDEO,
}

class MainActivity : ComponentActivity() {
    private var launcherSettingsRequest by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SettingsRepo.init(this)
        openSettingsFrom(intent, navigate = savedInstanceState == null)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            IslandTheme() {
                AppSystemBars()
                AppRoot(launcherSettingsRequest)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openSettingsFrom(intent)
    }

    private fun openSettingsFrom(intent: Intent, navigate: Boolean = true) {
        LauncherVisibility.onSettingsOpened(this, intent)
        if (!navigate || SettingsRepo.setupPending) return
        if (intent.action == TileService.ACTION_QS_TILE_PREFERENCES ||
            intent.action == Intent.ACTION_APPLICATION_PREFERENCES
        ) launcherSettingsRequest++
    }

    override fun onResume() {
        super.onResume()
        LauncherVisibility.refresh(this)
        // «Не выгружать остров»: из фона Android может не запустить службу — запускаем, пока приложение открыто
        KeepAliveService.sync(this)
    }
}

@Composable
private fun AppRoot(launcherSettingsRequest: Int) {
    var setupPending by remember { mutableStateOf(SettingsRepo.setupPending) }
    val context = LocalContext.current
    if (setupPending) {
        LangScope {
            SetupScreen {
                SettingsRepo.finishSetup(UpdateChecker.currentVersion(context))
                setupPending = false
            }
        }
        return
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var stack by rememberSaveable { mutableStateOf(listOf<Screen>()) }
    var forward by remember { mutableStateOf(true) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var bottomBarHeight by remember { mutableStateOf(0.dp) }
    val open: (Screen) -> Unit = {
        forward = true
        stack = stack + it
    }
    val back: () -> Unit = {
        forward = false
        stack = stack.dropLast(1)
    }
    BackHandler(enabled = stack.isNotEmpty(), onBack = back)
    LaunchedEffect(launcherSettingsRequest) {
        if (launcherSettingsRequest > 0) {
            tab = 3
            forward = true
            stack = listOf(Screen.LAUNCHER)
        }
    }

    // Раз в 3 часа спрашиваем GitHub, не вышла ли новая версия; после обновления — «Что нового»
    LaunchedEffect(Unit) { UpdateChecker.check(context.applicationContext, force = false) }
    // Сменили язык — экраны рисуются заново на нём, а открытая вкладка и экран остаются
    LangScope {
        WhatsNewDialog()

        val glass = rememberGlassBackdrop()
        val navBar = remember { NavBarState() }
        Box(Modifier.fillMaxSize().background(Ui.Bg)) {
          CompositionLocalProvider(LocalGlassBackdrop provides glass, LocalNavBar provides navBar) {
            Box(Modifier.fillMaxSize().glassSource(glass)) {
            val key = stack.lastOrNull()?.name ?: "tab$tab"
            AnimatedContent(
                targetState = key,
                transitionSpec = {
                    if (targetState.startsWith("tab") && initialState.startsWith("tab")) {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(120))
                    } else if (forward) {
                        (slideInHorizontally(iosSpring()) { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally(iosSpring()) { -it / 8 } + fadeOut())
                    } else {
                        (slideInHorizontally(iosSpring()) { -it / 8 } + fadeIn()) togetherWith (slideOutHorizontally(iosSpring()) { it / 4 } + fadeOut())
                    }
                },
                label = "nav",
            ) { k ->
                CompositionLocalProvider(LocalBottomBarHeight provides bottomBarHeight) {
                    when (k) {
                        Screen.SEARCH.name -> SearchScreen(searchQuery, { searchQuery = it }, back, open)
                        "tab0" -> HomeScreen(open)
                        "tab1" -> FeaturesScreen(open)
                        "tab2" -> CapsuleScreen(open)
                        "tab3" -> AppInfoScreen(open)
                        Screen.EXTRAS.name -> com.kyotaah.drizaki.ui.screens.ExtrasScreen(back)
                        Screen.CARDS.name -> CardsScreen(back, { open(Screen.VIDEO) }) { open(Screen.INSTRUCTION) }
                        Screen.VIDEO.name -> com.kyotaah.drizaki.ui.screens.VideoScreen(back)
                        Screen.EVENTS.name -> EventsScreen(back)
                        Screen.GESTURES.name -> GesturesScreen(back)
                        Screen.LYRICS.name -> LyricsScreen(back)
                        Screen.SIZE.name -> SizeScreen(back)
                        Screen.COLORS.name -> ColorsScreen(back)
                        Screen.PLAYER_LOOK.name -> PlayerAppearanceScreen(back)
                        Screen.PLAYER_CAPSULE.name -> PlayerAppearanceScreen(back, initiallyExpanded = false)
                        Screen.INSTRUCTION.name -> InstructionScreen(back)
                        Screen.ABOUT.name -> IdeaScreen(back)
                        Screen.DIAG.name -> DiagScreen(back)
                        Screen.DEVICE.name -> DeviceInsightsScreen(back)
                        Screen.ACTIVITY_MANAGER.name -> ActivityManagerScreen(back)
                        Screen.RELIABILITY.name -> ReliabilityScreen(back)
                        Screen.PAYDIAG.name -> PayDiagScreen(back)
                        Screen.KEEPALIVE.name -> KeepAliveScreen(back)
                        Screen.LAUNCHER.name -> LauncherScreen(back)
                        Screen.BANKS.name -> BanksScreen(back)
                        Screen.LOOK.name -> LookScreen(back)
                        Screen.ANIM.name -> AnimScreen(back)
                        Screen.EFFECTS.name -> EffectsScreen(back)
                        Screen.BANNERS.name -> BannersScreen(back)
                        Screen.PERMISSIONS.name -> PermissionsScreen(back, open)
                        Screen.TESTS.name -> TestsScreen(back)
                        Screen.NOTIFICATIONS.name -> NotificationsScreen(back, open)
                        Screen.NOTIF_APPS.name -> NotifAppsScreen(back)
                        Screen.NOTIF_DIAG.name -> NotifDiagScreen(back)
                        Screen.FONT.name -> FontScreen(back)
                        Screen.BEHAVIOR.name -> BehaviorScreen(back)
                    }
                }
            }
            }

            // Frosted status-bar strip: content blurs under the clock and icons
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .glassBar(androidx.compose.ui.graphics.RectangleShape, Ui.Bg, hairline = androidx.compose.ui.graphics.Color.Transparent))

            // iOS inline navigation bar: the large title collapses into it on scroll
            if (navBar.progress > 0.02f) {
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().graphicsLayer { alpha = navBar.progress }) {
                    Box(
                        Modifier.fillMaxWidth()
                            .glassBar(androidx.compose.ui.graphics.RectangleShape, Ui.Bg,
                                hairline = androidx.compose.ui.graphics.Color.Transparent, tintAlpha = 0.78f)
                            .statusBarsPadding().height(44.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        navBar.onBack?.let { back ->
                            Box(Modifier.align(Alignment.CenterStart).padding(start = 8.dp)) {
                                IconAction(Icons.AutoMirrored.Rounded.ArrowBack, tr("Назад", "Back"), back)
                            }
                        }
                        Text(navBar.title, color = Ui.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                            modifier = Modifier.padding(horizontal = 56.dp))
                    }
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(0.5.dp).background(Ui.Divider))
                }
            }

            AnimatedVisibility(
                visible = stack.isEmpty(),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                BottomBar(tab, onHeightChange = { bottomBarHeight = it }) { tab = it }
            }
          }
        }
    }
}

/** Вкладки: главная, что показывает остров, как он выглядит, и о приложении — отдельно от настроек. */
private fun tabTitles() = listOf(tr("Главная", "Home"), tr("Функции", "Features"), tr("Оформление", "Appearance"), tr("О приложении", "About"))

@Composable
private fun BottomBar(selected: Int, onHeightChange: (Dp) -> Unit, onSelect: (Int) -> Unit) {
    val icons = listOf(
        ImageVector.vectorResource(R.drawable.ic_tab_island),
        Icons.Rounded.Widgets,
        Icons.Rounded.Palette,
        Icons.Rounded.Info,
    )
    val density = LocalDensity.current
    val titles = tabTitles()
    // iOS tab bar: edge-to-edge frosted bar, hairline on top, 10sp medium labels, tinted selection, no shadow.
    Column(
        Modifier
            .fillMaxWidth()
            .onSizeChanged { onHeightChange(with(density) { it.height.toDp() }) }
            .glassBar(androidx.compose.ui.graphics.RectangleShape, Ui.Nav,
                hairline = androidx.compose.ui.graphics.Color.Transparent, tintAlpha = 0.78f)
            .navigationBarsPadding(),
    ) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(Ui.Divider))
        Row(Modifier.fillMaxWidth().height(49.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            titles.forEachIndexed { index, title ->
                val on = index == selected
                val tint by animateColorAsState(if (on) Ui.Primary else Ui.Sub, tween(150), label = "tab")
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .selectable(on, role = Role.Tab, onClick = { onSelect(index) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icons[index], title, tint = tint, modifier = Modifier.size(25.dp))
                        val features = when (index) {
                            1 -> NewFeature.functions
                            2 -> NewFeature.appearance
                            else -> emptySet()
                        }
                        NewFeatureDot(features, Modifier.align(Alignment.TopEnd).padding(top = 0.dp, end = 0.dp), color = Tile.Orange)
                    }
                    Text(title, color = tint, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1,
                        fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** iOS spring: stiffness 350, critically damped (no overshoot). */
private fun <T> iosSpring() = androidx.compose.animation.core.spring<T>(dampingRatio = 1f, stiffness = 350f)
