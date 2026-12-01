package com.dvlvnt.kur.data

import kotlinx.serialization.Serializable

// Eski (web) Kur'un "kur.v1" kaydıyla aynı alan adları: yedek dosyası doğrudan içe alınabilsin.

@Serializable
data class CurPair(val id: String, val b: String, val q: String)

@Serializable
data class Alarm(
    val id: String,
    val pair: String,
    val type: String = "up", // up | down | near | chg
    val value: Double = 0.0,
    val repeat: Boolean = false,
    val active: Boolean = true,
    val name: String? = null,
    val loud: Boolean = false,
)

@Serializable
data class AlarmState(val armed: Boolean = true, val side: Int? = null, val firedAt: Long? = null)

@Serializable
data class Fee(val p: Double = 0.0, val f: Double = 0.0)

@Serializable
data class Conv(
    val amt: Double = 100.0,
    val b: String = "EUR",
    val q: String = "TRY",
    val more: List<String> = emptyList(),
    val fee: Fee = Fee(),
)

@Serializable
data class Summary(val on: Boolean = true, val h: Int = 5, val m: Int = 30)

@Serializable
data class Weekly(val on: Boolean = true, val d: Int = 7, val h: Int = 18, val m: Int = 0)

@Serializable
data class Payment(
    val id: String,
    val date: String,
    val kind: String = "gold", // gold | tl | cur
    val qty: Double? = null,
    val unit: String = "g",
    val karat: Int = 22,
    val tl: Double? = null,
    val price: Double? = null,
    val has: Double = 0.0,
)

@Serializable
data class Plan(val qty: Double = 1.0, val unit: String = "g", val karat: Int = 22, val day: Int = 1, val remind: Boolean = true)

@Serializable
data class Debt(
    val id: String,
    val who: String? = null,
    val date: String,
    val qty: Double? = null,
    val unit: String = "g",
    val karat: Int = 22,
    val recv: Double? = null,
    val note: String? = null,
    val payments: List<Payment> = emptyList(),
    val prem: Double? = null,
    val plan: Plan? = null,
    val cur: String? = null, // null: altın borcu; "EUR", "USD", "TRY"…: para borcu
    val p0: Double? = null,  // borç alındığı gün: saf gram altın fiyatı ya da kur
)

@Serializable
data class Lot(
    val id: String,
    val kind: String = "buy",
    val cur: String,
    val qty: Double? = null,
    val unit: String? = null,
    val karat: Int? = null,
    val amt: Double = 0.0,
    val cost: Double? = null,
    val date: String? = null,
    val note: String? = null,
)

@Serializable
data class Hold(val base: String = "TRY", val lots: List<Lot> = emptyList())

@Serializable
data class Send(
    val id: String,
    val date: String,
    val from: String,
    val to: String,
    val amount: Double = 0.0,
    val fee: Double? = null,
    val recv: Double? = null,
    val mkt: Double? = null,
)

@Serializable
data class Peak(val hi: Double = 0.0, val at: Long = 0)

@Serializable
data class AppState(
    val key: String = "",
    val theme: String = "tv", // tv | spot | gece
    val chart: String = "candle", // candle | line | area
    val v3: Boolean = false,
    val every: Int = 1,
    val haptic: Boolean = true,
    val summary: Summary = Summary(),
    val weekly: Weekly = Weekly(),
    val pairs: List<CurPair> = DEFAULT_PAIRS,
    val conv: Conv = Conv(),
    val alarms: List<Alarm> = emptyList(),
    val astate: Map<String, AlarmState> = emptyMap(),
    val sends: List<Send> = emptyList(),
    val debts: List<Debt> = emptyList(),
    val hold: Hold = Hold(),
    val peaks: Map<String, Peak> = emptyMap(),
    val lock: Boolean = false,
    val mini: String = "",
    val notes: Map<String, String> = emptyMap(),
    val salary: Salary? = null,
    val jew: List<JewPrice> = emptyList(),
    val peakOn: Boolean = true,
    val cmp: List<String> = emptyList(),
    val autoNight: Boolean = false,
    val nightFrom: Int = 22 * 60,
    val nightTo: Int = 7 * 60,
    val hide: Boolean = false,      // gizli mod: rakamlar •••
    val wHide: Boolean = false,     // widget'ta borç tutarını gizle
    val secure: Boolean = false,    // ekran görüntüsünü engelle
    val lockAfter: Int = 60,        // saniye: 0 hemen
    val lockScope: String = "all",  // all | debts
)

@Serializable
data class Salary(val amt: Double = 0.0, val cur: String = "EUR", val day: Int = 10)

/** Kuyumcunun söylediği gram satış fiyatı */
@Serializable
data class JewPrice(val id: String, val date: String, val karat: Int = 22, val price: Double = 0.0, val shop: String? = null, val pure: Double? = null)

val DEFAULT_PAIRS = listOf("EUR" to "TRY", "EUR" to "PLN", "PLN" to "TRY", "USD" to "TRY", "XAUG" to "TRY")
    .map { (b, q) -> CurPair("$b/$q", b, q) }

fun newId(): String = (1..7).map { "abcdefghijklmnopqrstuvwxyz0123456789".random() }.joinToString("")
