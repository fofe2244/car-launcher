package com.carlauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class AppEntry(val label: String, val pkg: String, val icon: ImageBitmap?)

@Composable
fun SheetHost(ctl: Ctl, apps: List<AppEntry>, v: View) {
    val p = LocalPal.current; val t = LocalStr.current
    if (ctl.sheet == Sheet.NONE) { choice = null; return }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .6f)).tap { ctl.sheet = Sheet.NONE }, contentAlignment = Alignment.Center) {
        Column(Modifier.width(1000.dp).fillMaxHeight(0.86f).clip(RoundedCornerShape(38.dp)).background(p.card)
            .tap { }.padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val title = when (ctl.sheet) { Sheet.APPS -> t.apps; Sheet.SETTINGS -> t.settings; Sheet.MUSIC -> t.music; Sheet.PICK_CARPLAY -> "${t.pickApp} · ${t.carplay}"; Sheet.PICK_MAPS -> "${t.pickApp} · ${t.maps}"; Sheet.PICK_RADIO -> "${t.pickApp} · ${t.radio}"; Sheet.ACCEL -> "${v.accLabel} ${t.kmh}"; Sheet.OIL -> t.maint; Sheet.MARK -> t.markTitle; else -> "" }
                if (ctl.sheet == Sheet.HUB) HubTabs(ctl) else T(title, 24.sp, weight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(48.dp).clip(CircleShape).background(p.card2).tap { ctl.sheet = Sheet.NONE }, contentAlignment = Alignment.Center) { Icon(Ico.CLOSE, p.txt, 22.dp, stroke = 2f) }
            }
            Spacer(Modifier.height(16.dp))
            when (ctl.sheet) {
                Sheet.APPS -> { if (ctl.prefs.layout != GLASS && ctl.prefs.layout != 3) Tools(ctl); AppsGrid(apps) { ctl.sheet = Sheet.NONE; ctl.launchPkg(it.pkg) } }
                Sheet.PICK_CARPLAY -> AppsGrid(apps) { ctl.prefs.setCarplayPackage(it.pkg); ctl.sheet = Sheet.NONE }
                Sheet.PICK_MAPS -> AppsGrid(apps) { ctl.prefs.setMapsPackage(it.pkg); ctl.sheet = Sheet.NONE }
                Sheet.PICK_RADIO -> AppsGrid(ctl.radios + apps) { ctl.sheet = Sheet.NONE; ctl.system("radio:${it.pkg}") }
                Sheet.SETTINGS -> SettingsBody(ctl, v)
                Sheet.MUSIC -> MusicBody(ctl)
                Sheet.ACCEL -> AccelBody(ctl, v)
                Sheet.OIL -> OilBody(ctl, v)
                Sheet.HUB -> HubBody(ctl, v)
                Sheet.MARK -> MarkBody(ctl)
                else -> {}
            }
        }
    }
    ChoiceList()
}

/** Radio, trips, nearby and marking: one row above the apps, so the dock keeps three buttons. */
@Composable
private fun Tools(ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(Triple(Ico.RADIO, t.radio) { ctl.sheet = Sheet.NONE; ctl.system("radio") }, Triple(Ico.ROUTE, t.trips) { ctl.hubTab = 0; ctl.sheet = Sheet.HUB }, Triple(Ico.PIN, t.nearby) { ctl.hubTab = 2; ctl.sheet = Sheet.HUB }, Triple(Ico.PIN_ADD, t.markHere) { ctl.openMark() }).forEach { (i, l, f) ->
            Row(Modifier.weight(1f).height(62.dp).clip(RoundedCornerShape(18.dp)).background(p.card2).tap(onClick = f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { Icon(i, p.acc, 26.dp); Spacer(Modifier.width(10.dp)); T(l, 17.sp, weight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun AppsGrid(apps: List<AppEntry>, onPick: (AppEntry) -> Unit) {
    val p = LocalPal.current
    LazyVerticalGrid(GridCells.Fixed(6), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(apps, key = { it.pkg }) { a ->
            Column(Modifier.height(134.dp).clip(RoundedCornerShape(26.dp)).tap { onPick(a) }.padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (a.icon != null) Image(a.icon, null, Modifier.size(76.dp))
                else Box(Modifier.size(76.dp).clip(RoundedCornerShape(20.dp)).background(p.acc), contentAlignment = Alignment.Center) { T(a.label.removePrefix("ال").take(1), 26.sp, p.onAcc, weight = FontWeight.Bold) }
                Spacer(Modifier.height(8.dp)); T(a.label, 15.sp, weight = FontWeight.Medium)
            }
        }
    }
}

private val LocalInGroup = compositionLocalOf { false }

/** Several settings on one sheet of glass, separated by hairlines. */
@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPal.current
    Column(Modifier.padding(bottom = 16.dp)) {
        T(title, 15.sp, p.mut, weight = FontWeight.Medium, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(p.card2)) { CompositionLocalProvider(LocalInGroup provides true) { content() } }
    }
}

/** One setting: its name, and the control. Inside a [Group] it draws a hairline, alone it is its own card. */
@Composable
internal fun Row2(label: String, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val p = LocalPal.current; val inside = LocalInGroup.current; val line = p.txt.copy(alpha = .09f)
    Row((if (inside) Modifier.fillMaxWidth().drawBehind { drawLine(line, Offset(20.dp.toPx(), size.height), Offset(size.width - 20.dp.toPx(), size.height), 1.dp.toPx()) }
        else Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(p.card2)).let { if (onClick != null) it.tap(onClick = onClick) else it }.heightIn(min = 72.dp).padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        T(label, 18.sp, weight = FontWeight.Medium, modifier = Modifier.weight(1f)); Spacer(Modifier.width(16.dp)); content()
    }
}

/** A setting that opens something. */
@Composable
private fun NavRow(label: String, onClick: () -> Unit) { val p = LocalPal.current; val rtl = LocalStr.current.ar; Row2(label, onClick) { Icon(if (rtl) "M14.500 6l-6 6 6 6" else "M9.500 6l6 6-6 6", p.mut, 22.dp, stroke = 2.2f) } }

/** The open choice list. Drawn by [SheetHost] inside our own canvas: a system popup would ignore its scale and bring back Android's buttons. */
private class Choice(val options: List<String>, val current: String, val pick: (Int) -> Unit)
private var choice by mutableStateOf<Choice?>(null)

@Composable
private fun ChoiceList() {
    val c = choice ?: return; val p = LocalPal.current
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .55f)).tap { choice = null }, contentAlignment = Alignment.Center) {
        val st = rememberLazyListState((c.options.indexOf(c.current) - 3).coerceAtLeast(0))
        LazyColumn(Modifier.width(460.dp).heightIn(max = 560.dp).clip(RoundedCornerShape(34.dp)).background(if (p.light) Color.White else Color(0xFF2A2C31)), st, contentPadding = PaddingValues(vertical = 10.dp)) {
            itemsIndexed(c.options) { i, o ->
                val on = o == c.current
                Row(Modifier.fillMaxWidth().height(66.dp).tap { choice = null; c.pick(i) }.padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(o, 20.sp, if (on) p.txt else p.txt.copy(alpha = .8f), weight = if (on) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f)); if (on) Icon(Ico.CHECK, p.acc, 26.dp, stroke = 2.4f)
                }
            }
        }
    }
}

/** The chosen value with a chevron, no box: tapping opens the list. */
@Composable
private fun Drop(current: String, options: List<String>, onPick: (Int) -> Unit) {
    val p = LocalPal.current
    Row(Modifier.height(52.dp).clip(CircleShape).tap { choice = Choice(options, current, onPick) }.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        T(current, 18.sp, p.mut, weight = FontWeight.Medium); Spacer(Modifier.width(10.dp)); Icon("M8 9.500l4-4 4 4M8 14.500l4 4 4-4", p.mut, 22.dp, stroke = 2f)
    }
}

@Composable
internal fun Stepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val p = LocalPal.current
    Ltr { Row(Modifier.height(50.dp).clip(CircleShape).background(p.txt.copy(alpha = .1f)), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(60.dp, 50.dp).tap(onClick = onMinus), contentAlignment = Alignment.Center) { Icon("M6 12h12", p.txt, 22.dp, stroke = 2.4f) }
        Box(Modifier.widthIn(min = 64.dp), contentAlignment = Alignment.Center) { T(value, 20.sp, font = Fonts.inter, weight = FontWeight.SemiBold) }
        Box(Modifier.size(60.dp, 50.dp).tap(onClick = onPlus), contentAlignment = Alignment.Center) { Icon("M6 12h12M12 6v12", p.txt, 22.dp, stroke = 2.4f) }
    } }
}

@Composable
internal fun Sw(on: Boolean, set: (Boolean) -> Unit) {
    val p = LocalPal.current; val f = androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, androidx.compose.animation.core.tween(180), label = "sw"); val rtl = LocalStr.current.ar; val off = p.txt.copy(alpha = .16f)
    Box(Modifier.size(64.dp, 38.dp).clip(CircleShape).tap { set(!on) }.drawBehind {
        drawRect(androidx.compose.ui.graphics.lerp(off, p.acc, f.value)); val r = size.height / 2; val g = if (rtl) 1 - f.value else f.value
        val c = Offset(r + (size.width - 2 * r) * g, r); drawCircle(Color.Black.copy(alpha = .18f), r - 2.dp.toPx(), c + Offset(0f, 1.5.dp.toPx())); drawCircle(Color.White, r - 3.dp.toPx(), c)
    })
}

/** Quiet capsule: accent text on a breath of the same colour. */
@Composable
internal fun Btn(label: String, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(Modifier.height(50.dp).clip(CircleShape).background(p.acc.copy(alpha = .17f)).tap(onClick = onClick).padding(horizontal = 24.dp), contentAlignment = Alignment.Center) { T(label, 17.sp, if (p.light) lerp(p.acc, Color.Black, .35f) else p.acc, weight = FontWeight.Bold) }
}

@Composable
private fun SettingsBody(ctl: Ctl, v: View) {
    val p = LocalPal.current; val t = LocalStr.current; val pr = ctl.prefs
    val l = LAYOUTS[pr.layout]
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Group(t.gLook) {
        run { BrightCard(ctl, Modifier.fillMaxWidth()) }
        run { Row2(t.autoB) { Sw(pr.autoBright) { pr.setAutoBrightOn(it); ctl.overridePhaseStart = -1 } } }
        run { Row2(t.layout) { Drop("${pr.layout + 1} · ${if (t.ar) l.ar else l.en}", LAYOUTS.mapIndexed { i, x -> "${i + 1} · ${if (t.ar) x.ar else x.en}" }) { pr.setLayoutIdx(it) } } }
        if (pr.layout != VICE) { Row2(t.liveRoad) { Sw(pr.liveRoad) { pr.setLiveRoadOn(it) } } }
        run {
            Row2(t.accent) {
                val cur = if (pr.accent >= 0) pr.accent else l.accent
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ACCENTS.forEachIndexed { i, a ->
                        Box(Modifier.size(40.dp).clip(CircleShape).background(a.color).then(if (i == cur) Modifier.border(3.dp, p.txt, CircleShape) else Modifier).tap { pr.setAccentIdx(i) })
                    }
                }
            }
        }
        run {
            Row2(t.background) {
                val cur = if (pr.background >= 0) pr.background else l.bg
                Drop(if (t.ar) BGS[cur].ar else BGS[cur].en, BGS.map { if (t.ar) it.ar else it.en }) { pr.setBackgroundIdx(it) }
            }
        }
        run { Row2(t.autoTheme) { Sw(pr.autoTheme) { pr.setAutoThemeOn(it) } } }
        run { Row2(t.language) { LangToggle(ctl) } }
        run {
            Row2(t.fontSize) {
                val steps = listOf(0.9f, 1f, 1.12f, 1.25f, 1.4f)
                val cur = steps.indices.minByOrNull { kotlin.math.abs(steps[it] - pr.fontScale) } ?: 1
                Drop(t.fontSizes[cur], t.fontSizes) { pr.setFontScaleV(steps[it]) }
            }
        }
        } }
        item { Group(t.gAlerts) {
        run { Row2(t.margin) { Stepper("+${pr.margin}", { pr.setMarginKmh(pr.margin - 5) }, { pr.setMarginKmh(pr.margin + 5) }) } }
        run { Row2(t.fallback) { Stepper("${pr.fallbackLimit}", { pr.setFallbackKmh(pr.fallbackLimit - 10) }, { pr.setFallbackKmh(pr.fallbackLimit + 10) }) } }
        run { Row2(t.cams) { Sw(pr.cameraAlerts) { pr.setCameraAlertsOn(it) } } }
        run {
            Row2(t.sound) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Btn(t.test) { ctl.system("sound") }
                    Drop(t.sounds[pr.soundStyle.coerceIn(0, 4)], t.sounds) { pr.setSoundStyleIdx(it); ctl.system("sound") }
                }
            }
        }
        run { Row2(t.camSound) { Sw(pr.camSound) { pr.setCamSoundOn(it) } } }
        run { Row2(t.overSound) { Sw(pr.overSound) { pr.setOverSoundOn(it) } } }
        run {
            Row2(t.prayerAlert) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val mins = listOf(5, 10, 15, 20, 30)
                    if (pr.prayerAlert) Drop(t.beforeTxt(pr.prayerBefore), mins.map { t.beforeTxt(it) }) { pr.setPrayerBeforeMin(mins[it]) }
                    Sw(pr.prayerAlert) { pr.setPrayerAlertOn(it) }
                }
            }
        }
        run {
            Row2(t.overlay) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (pr.overlayOn && !ctl.overlayAllowed) Btn(t.allowOverlay) { ctl.system("overlay") }
                    Sw(pr.overlayOn) { pr.setOverlayOnV(it); if (it && !ctl.overlayAllowed) ctl.system("overlay") }
                }
            }
        }
        if (pr.overlayOn) { Row2(t.overlayAlways) { Sw(pr.overlayAlways) { pr.setOverlayAlwaysV(it) } } }
        } }
        item { Group(t.gCar) {
        run {
            // Car odometer: the user types the real reading once; GPS distance keeps adding to it.
            var editing by remember { mutableStateOf(false) }
            var text by remember { mutableStateOf("") }
            Row2(t.carOdo) {
                if (!editing) Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ltr { T("${v.odo} ${t.km}", 22.sp, weight = FontWeight.Bold) }
                    Btn(t.edit) { text = v.s.odoKm.toLong().toString(); editing = true }
                } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ltr {
                        BasicTextField(text, { n -> text = n.filter { it.isDigit() }.take(7) }, singleLine = true,
                            textStyle = TextStyle(color = p.txt, fontSize = 24.sp, fontWeight = FontWeight.Bold), cursorBrush = SolidColor(p.acc),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(170.dp).clip(RoundedCornerShape(12.dp)).background(p.line).padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                    Btn(t.save) { text.toLongOrNull()?.let { com.carlauncher.core.Core.engine.setOdo(it.toDouble()) }; editing = false }
                    Btn(t.cancel) { editing = false }
                }
            }
        }
        run { Row2(t.maint) { Btn(if (v.maintDue.isNotEmpty()) "${t.maintDueT}: ${v.maintDue.size}" else if (v.oilLeft != null) "${t.oil} · ${t.oilLeftTxt(v.oilLeft)}" else t.edit) { ctl.sheet = Sheet.OIL } } }
        run {
            Row2(t.autoRec) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (ctl.bgAllowed && ctl.battAllowed) T(t.autoRecOn, 16.sp, p.acc, weight = FontWeight.Bold)
                    else Btn(if (ctl.bgAllowed) t.autoRecLast else t.autoRecAllow) { ctl.system("autorec") }
                }
            }
        }
        run { Row2(t.tripLog) { Sw(pr.tripLog) { pr.setTripLogOn(it) } } }
        run { Row2(t.radio) { Btn(t.pickRadio) { ctl.system("radiopick") } } }
        } }
        item { Group(t.gSystem) {
        run {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val U = com.carlauncher.core.Updater
            val st = U.state
            Row2("${t.updates} · ${t.version} ${remember { U.installedName(ctx) }}") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(t.updState(st.name, U.newName, (U.progress * 100).toInt()), 14.sp, if (st == com.carlauncher.core.Updater.St.AVAILABLE) p.acc else p.mut)
                    if (st == com.carlauncher.core.Updater.St.AVAILABLE || st == com.carlauncher.core.Updater.St.NEED_PERMISSION || st == com.carlauncher.core.Updater.St.FAILED && U.newName.isNotEmpty()) Btn(t.installUpd) { ctl.system("update") }
                    else if (st != com.carlauncher.core.Updater.St.CHECKING && st != com.carlauncher.core.Updater.St.DOWNLOADING && st != com.carlauncher.core.Updater.St.INSTALLING) Btn(t.checkUpd) { ctl.system("check") }
                }
            }
        }
        NavRow(t.defLauncher) { ctl.system("home") }; NavRow(t.stockLauncher) { ctl.system("stock") }; NavRow(t.sysBright) { ctl.system("write") }; NavRow(t.notifAccess) { ctl.system("notif") }; NavRow(t.diag) { ctl.system("diag") }
        run { Row2(t.radioData) { Btn(t.radioSave) { ctl.system("radioexport") } } }
        run { Row2(t.simMode) { Sw(pr.simulate) { pr.setSimulateOn(it) } } }
        } }
        item { T("${t.longPress} (${t.maps} / ${t.carplay}) · ${t.osm}", 13.sp, p.mut) }
    }
}

@Composable
private fun MusicBody(ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val np = ctl.nowPlaying
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(210.dp).clip(RoundedCornerShape(40.dp)).background(p.card2), contentAlignment = Alignment.Center) { MediaArt(ctl) { Icon(Ico.MUSIC, p.acc, 70.dp) } }
        Spacer(Modifier.height(18.dp)); T(np.title ?: t.nothing, 26.sp, weight = FontWeight.Bold); T(np.artist ?: "", 16.sp, p.mut)
        Spacer(Modifier.height(20.dp)); MediaButtons(ctl, 72.dp)
        Spacer(Modifier.height(18.dp)); Btn(t.openRadio) { ctl.sheet = Sheet.NONE; ctl.system("radio") }
        if (!ctl.notifAllowed) { Spacer(Modifier.height(24.dp)); Btn(t.notifAccess) { ctl.system("notif") } }
    }
}

@Composable
private fun AccelBody(ctl: Ctl, v: View) {
    val p = LocalPal.current; val t = LocalStr.current; val s = v.s
    val running = s.run0100 != null
    val big = when { running -> v.run0100; s.last0100 != null -> v.last0100; else -> "0.0" }
    val pr = v.p; val rolling = pr.accFrom > 0
    val status = when { running -> t.timing; s.armed0100 -> if (rolling) t.readyRolling(pr.accFrom) else t.ready; else -> if (rolling) t.autoRolling(pr.accFrom) else t.auto0100 }
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1.3f), horizontalAlignment = Alignment.CenterHorizontally) {
            Ltr { Row(verticalAlignment = Alignment.Bottom) { T(big, 150.sp, if (running) p.acc else p.txt, Fonts.rally, lh = 150.sp); T(" s", 36.sp, p.mut, Fonts.rally) } }
            Spacer(Modifier.height(8.dp))
            T(status, 18.sp, if (s.armed0100 || running) p.acc else p.mut, weight = FontWeight.Medium)
            Spacer(Modifier.height(18.dp))
            Ltr {
                Box(Modifier.fillMaxWidth(0.85f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(p.card2)) {
                    Box(Modifier.fillMaxWidth(((s.speed - pr.accFrom) / (pr.accTo - pr.accFrom).toFloat()).coerceIn(0f, 1f)).fillMaxHeight().background(p.acc))
                }
            }
            Spacer(Modifier.height(6.dp)); Ltr { T("${v.speed} / ${pr.accTo} ${t.kmh}", 16.sp, p.mut) }
        }
        Column(Modifier.weight(1f).padding(start = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // speed range: quick presets + from/to steppers
            T(t.accRange, 15.sp, p.mut)
            Ltr {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to 60, 0 to 100, 0 to 120, 0 to 200, 60 to 120, 80 to 120, 100 to 200).forEach { (f, to) ->
                        val on = pr.accFrom == f && pr.accTo == to
                        Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp)).background(if (on) p.acc else p.card2).tap { pr.setAccRange(f, to) }, contentAlignment = Alignment.Center) {
                            T("$f–$to", 13.sp, if (on) p.onAcc else p.txt, weight = FontWeight.Bold)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                T(t.from, 15.sp, p.mut); Stepper("${pr.accFrom}", { pr.setAccRange(pr.accFrom - 10, pr.accTo) }, { pr.setAccRange(pr.accFrom + 10, maxOf(pr.accTo, pr.accFrom + 20)) })
                Spacer(Modifier.weight(1f))
                T(t.to, 15.sp, p.mut); Stepper("${pr.accTo}", { pr.setAccRange(pr.accFrom, pr.accTo - 10) }, { pr.setAccRange(pr.accFrom, pr.accTo + 10) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(p.card2).padding(18.dp)) { T(t.last, 15.sp, p.mut); Ltr { T(v.last0100 + " s", 34.sp, font = Fonts.rally) } }
                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(p.card2).padding(18.dp)) { T(t.best, 15.sp, p.mut); Ltr { T(v.best0100 + " s", 34.sp, p.acc, Fonts.rally) } }
            }
            Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(18.dp)).background(p.acc).tap { ctl.arm0100() }, contentAlignment = Alignment.Center) {
                T(t.newRun, 22.sp, p.onAcc, weight = FontWeight.Bold)
            }
            Box(Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(p.card2).tap { ctl.reset0100() }, contentAlignment = Alignment.Center) {
                T(t.reset, 18.sp)
            }
            T(t.safety, 13.sp, p.mut)
        }
    }
}
