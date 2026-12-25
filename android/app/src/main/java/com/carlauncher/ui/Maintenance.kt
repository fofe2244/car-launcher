package com.carlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlauncher.core.Core
import com.carlauncher.core.Maint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val WARN = Color(0xFFFFB020)
private val BAD = Color(0xFFE5484D)
private val OK = Color(0xFF2FD9A0)

private fun fmt(x: Float): String = if (x == x.toLong().toFloat()) x.toLong().toString() else String.format(Locale.US, "%.1f", x)

/** Text input that saves when it loses focus or on every valid change (numbers only when [number]). */
@Composable
private fun Field(initial: String, width: Dp, number: Boolean, decimal: Boolean = false, onValue: (String) -> Unit) {
    val p = LocalPal.current
    var text by remember(initial) { mutableStateOf(initial) }
    BasicTextField(text, { n ->
        val clean = if (!number) n.take(60) else n.filter { it.isDigit() || (decimal && it == '.') }.take(8)
        text = clean; onValue(clean)
    }, singleLine = true, textStyle = TextStyle(color = p.txt, fontSize = 20.sp, fontWeight = FontWeight.Bold), cursorBrush = SolidColor(p.acc),
        keyboardOptions = KeyboardOptions(keyboardType = if (!number) KeyboardType.Text else if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = Modifier.width(width).clip(RoundedCornerShape(12.dp)).background(p.card).border(1.5.dp, p.acc.copy(alpha = .7f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 9.dp))
}

@Composable
internal fun OilBody(ctl: Ctl, v: View) {
    val p = LocalPal.current; val t = LocalStr.current; val pr = ctl.prefs
    val odo = v.s.odoKm
    val days = remember { SimpleDateFormat("d/M/yyyy", Locale.US) }
    pr.maintRev   // re-read item dates after "done"
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row2(t.maintAlerts) {
                Switch(pr.maintAlerts, { pr.setMaintAlertsV(it) }, colors = SwitchDefaults.colors(checkedTrackColor = p.acc, checkedThumbColor = Color.White))
            }
        }
        // ------------------------------------------------ oil
        item { T("🛢  ${t.oil}", 20.sp, p.acc, weight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
        item {
            val st = Maint.oilStatus(pr, odo)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card2).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        if (st.kmLeft != null) {
                            T(t.oilLeftTxt(st.kmLeft), 28.sp, if (st.kmLeft < 0) BAD else if (st.due) WARN else OK, weight = FontWeight.Bold)
                            Ltr { T("${t.oilNext} ${String.format(Locale.US, "%,d", (pr.oilLast + pr.oilInterval).toLong())} ${t.km}", 15.sp, p.mut) }
                        } else T(t.oilUnset, 15.sp, WARN)
                    }
                    Btn(t.oilNow) { pr.setOilLastV(odo.toFloat()) }
                }
                if (st.kmLeft != null) {
                    val frac = (1f - st.kmLeft.toFloat() / pr.oilInterval).coerceIn(0f, 1f)
                    Ltr { Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(p.line)) { Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(if (st.due) WARN else p.acc)) } }
                }
            }
        }
        item {
            Row2(t.oilEvery) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(5000, 7500, 10000).forEach { k ->
                        val on = pr.oilInterval == k
                        Box(Modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).background(if (on) p.acc else p.line).tap { pr.setOilIntervalV(k) }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Ltr { T(String.format(Locale.US, "%,d", k), 15.sp, if (on) p.onAcc else p.txt, weight = FontWeight.Bold) }
                        }
                    }
                    Stepper(String.format(Locale.US, "%,d", pr.oilInterval), { pr.setOilIntervalV(pr.oilInterval - 500) }, { pr.setOilIntervalV(pr.oilInterval + 500) })
                }
            }
        }
        item { Row2(t.oilLastAt) { Ltr { Field(if (pr.oilLast >= 0) pr.oilLast.toLong().toString() else "", 170.dp, true) { it.toFloatOrNull()?.let(pr::setOilLastV) } } } }
        item { Row2(t.oilType) { Field(pr.oilType, 360.dp, false) { pr.setOilTypeV(it) } } }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(Triple(t.oilQty, pr.oilQty, pr::setOilQtyV), Triple("${t.oilPrice} (${t.sar})", pr.oilPrice, pr::setOilPriceV), Triple("${t.oilFilter} (${t.sar})", pr.oilFilter, pr::setOilFilterV)).forEach { (l, value, set) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(p.card2).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        T(l, 15.sp, p.mut); Ltr { Field(fmt(value), 120.dp, true, decimal = true) { s -> s.toFloatOrNull()?.let(set) } }
                    }
                }
            }
        }
        item {
            val oilCost = pr.oilQty * pr.oilPrice; val total = oilCost + pr.oilFilter
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.acc.copy(alpha = .14f)).border(1.5.dp, p.acc, RoundedCornerShape(18.dp)).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T(t.total, 15.sp, p.mut)
                    Ltr { T("${fmt(pr.oilQty)} × ${fmt(pr.oilPrice)} = ${fmt(oilCost)}  +  ${t.filter} ${fmt(pr.oilFilter)}", 15.sp, p.mut) }
                }
                Ltr { T("${fmt(total)} ${t.sar}", 34.sp, p.acc, weight = FontWeight.Bold) }
            }
        }
        // ------------------------------------------------ checklist
        item { T("✅  ${t.checklist}", 20.sp, p.acc, weight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp)) }
        Maint.items.forEach { it ->
            item(it.id) {
                val st = Maint.itemStatus(pr, it, odo)
                val color = when { !st.recorded -> p.mut; (st.kmLeft ?: 1) < 0 || (st.daysLeft ?: 1) < 0 -> BAD; st.due -> WARN; else -> OK }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.card2).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(color)); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        T(if (t.ar) it.ar else it.en, 17.sp, weight = FontWeight.Bold)
                        val every = listOfNotNull(if (it.km > 0) String.format(Locale.US, "%,d %s", it.km, t.km) else null, if (it.months > 0) "${it.months} ${t.monthsW}" else null).joinToString(" / ")
                        val last = if (st.recorded) " · ${t.lastDone} ${days.format(Date(pr.maintTime(it.id)))}" else ""
                        T("${t.every} $every$last", 13.sp, p.mut)
                    }
                    val left = when {
                        !st.recorded -> t.notRecorded
                        st.kmLeft != null && (st.daysLeft == null || st.kmLeft < st.daysLeft * 40) -> t.oilLeftTxt(st.kmLeft)
                        st.daysLeft != null -> t.daysLeftTxt(st.daysLeft)
                        else -> ""
                    }
                    T(left, 15.sp, color, weight = FontWeight.Bold); Spacer(Modifier.width(12.dp))
                    Btn(t.done) { pr.setMaintDone(it.id, odo.toFloat(), com.carlauncher.core.Clock.now()) }
                }
            }
        }
    }
}
