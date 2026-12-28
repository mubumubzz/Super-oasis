package com.example.cloud

import com.example.local.AlertKind
import com.example.local.AttendanceState
import com.example.local.CashMovementKind
import com.example.local.ChairState
import com.example.local.JobStatus
import com.example.local.JobType
import com.example.local.LeaveType
import com.example.local.LedgerKind
import com.example.local.LocalAccount
import com.example.local.LocalAlert
import com.example.local.LocalCashMovement
import com.example.local.LocalJob
import com.example.local.LocalLeaveRecord
import com.example.local.LocalLedgerEntry
import com.example.local.LocalService
import com.example.local.PayMethod
import com.example.local.SalonConfig
import com.example.local.UserRole
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue

object CloudSyncMappers {

    private fun Map<String, Any?>.clean(): Map<String, Any> {
        val out = linkedMapOf<String, Any>()
        for ((k, v) in this) {
            if (v != null) out[k] = v
        }
        return out
    }

    private fun asString(data: Map<String, Any?>, key: String, fallback: String = ""): String =
        (data[key] as? String) ?: fallback

    private fun asLong(data: Map<String, Any?>, key: String, fallback: Long = 0L): Long =
        (data[key] as? Number)?.toLong() ?: fallback

    private fun asInt(data: Map<String, Any?>, key: String, fallback: Int = 0): Int =
        (data[key] as? Number)?.toInt() ?: fallback

    private fun asDouble(data: Map<String, Any?>, key: String, fallback: Double = 0.0): Double =
        (data[key] as? Number)?.toDouble() ?: fallback

    private fun asBool(data: Map<String, Any?>, key: String, fallback: Boolean = false): Boolean =
        (data[key] as? Boolean) ?: fallback

    private inline fun <reified T : Enum<T>> asEnum(data: Map<String, Any?>, key: String, default: T): T {
        val raw = data[key] as? String ?: return default
        return enumValues<T>().firstOrNull { it.name == raw } ?: default
    }

    fun shopToMap(
        config: SalonConfig,
        ownerUid: String,
        memberUids: List<String>,
        memberEmails: List<String>,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val m = linkedMapOf<String, Any?>(
            "ownerUid" to ownerUid,
            "memberUids" to memberUids.distinct().take(30),
            "memberEmails" to memberEmails.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct().take(30),
            "salonName" to config.salonName.take(60),
            "salonNameAr" to config.salonNameAr.take(60),
            "salonPhone" to config.salonPhone.take(30),
            "salonAddressEn" to config.salonAddressEn.take(80),
            "salonAddressAr" to config.salonAddressAr.take(80),
            "vatNumber" to config.vatNumber.take(30),
            "vatPct" to config.vatPct.coerceIn(0, 30),
            "vatInclusive" to config.vatInclusive,
            "nextInvoiceNo" to config.nextInvoiceNo.coerceAtLeast(1),
            "defaultCommissionPct" to config.defaultCommissionPct.coerceIn(0, 100),
            "currencySymbol" to config.currencySymbol.take(6),
            "notifyAllTurnsForAdmin" to config.notifyAllTurnsForAdmin,
            "geofenceEnabled" to config.geofenceEnabled,
            "shopLatitude" to config.shopLatitude,
            "shopLongitude" to config.shopLongitude,
            "geofenceRadiusMeters" to config.geofenceRadiusMeters.coerceIn(5, 500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            m["createdAt"] = FieldValue.serverTimestamp()
        }
        return m.clean()
    }

    fun shopDocToConfig(doc: DocumentSnapshot, current: SalonConfig): SalonConfig {
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return current
        return current.copy(
            salonName = asString(data, "salonName", current.salonName).ifBlank { current.salonName },
            salonNameAr = asString(data, "salonNameAr", current.salonNameAr).ifBlank { current.salonNameAr },
            salonPhone = asString(data, "salonPhone", current.salonPhone),
            salonAddressEn = asString(data, "salonAddressEn", current.salonAddressEn),
            salonAddressAr = asString(data, "salonAddressAr", current.salonAddressAr),
            vatNumber = asString(data, "vatNumber", current.vatNumber),
            vatPct = asInt(data, "vatPct", current.vatPct).coerceIn(0, 30),
            vatInclusive = asBool(data, "vatInclusive", current.vatInclusive),
            nextInvoiceNo = asInt(data, "nextInvoiceNo", current.nextInvoiceNo).coerceAtLeast(1),
            defaultCommissionPct = asInt(data, "defaultCommissionPct", current.defaultCommissionPct).coerceIn(0, 100),
            currencySymbol = asString(data, "currencySymbol", current.currencySymbol).ifBlank { "AED " },
            notifyAllTurnsForAdmin = asBool(data, "notifyAllTurnsForAdmin", current.notifyAllTurnsForAdmin),
            geofenceEnabled = asBool(data, "geofenceEnabled", current.geofenceEnabled),
            shopLatitude = asDouble(data, "shopLatitude", current.shopLatitude),
            shopLongitude = asDouble(data, "shopLongitude", current.shopLongitude),
            geofenceRadiusMeters = asInt(data, "geofenceRadiusMeters", current.geofenceRadiusMeters).coerceIn(5, 500)
        )
    }

    fun accountToMap(
        acc: LocalAccount,
        ownerUid: String,
        memberUids: List<String>,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val m = linkedMapOf<String, Any?>(
            "ownerUid" to ownerUid,
            "memberUids" to memberUids.distinct().take(30),
            "username" to acc.username.take(40),
            "passwordSalt" to acc.passwordSalt.take(128),
            "passwordHash" to acc.passwordHash.take(256),
            "role" to acc.role.name,
            "displayName" to acc.displayName.take(60),
            "specialty" to acc.specialty.take(60),
            "cabinNumber" to acc.cabinNumber.take(12),
            "commissionPct" to acc.commissionPct.coerceIn(0, 100),
            "attendance" to acc.attendance.name,
            "chair" to acc.chair.name,
            "queueOrderMs" to acc.queueOrderMs,
            "checkedInAtMs" to acc.checkedInAtMs,
            "lastTurnStartedAtMs" to acc.lastTurnStartedAtMs,
            "breakStartedAtMs" to acc.breakStartedAtMs,
            "vacationStartedAtMs" to acc.vacationStartedAtMs,
            "activeJobId" to acc.activeJobId.take(64),
            "activeCustomerName" to acc.activeCustomerName.take(80),
            "todayJobs" to acc.todayJobs.coerceAtLeast(0),
            "todayRevenue" to acc.todayRevenue.coerceAtLeast(0L),
            "todayCommission" to acc.todayCommission.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) m["createdAt"] = FieldValue.serverTimestamp()
        return m.clean()
    }

    fun docToAccount(doc: DocumentSnapshot): LocalAccount? {
        val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val username = asString(d, "username")
        if (username.isBlank()) return null
        return LocalAccount(
            id = doc.id,
            username = username,
            passwordSalt = asString(d, "passwordSalt"),
            passwordHash = asString(d, "passwordHash"),
            role = asEnum(d, "role", UserRole.STYLIST),
            displayName = asString(d, "displayName", username),
            specialty = asString(d, "specialty"),
            cabinNumber = asString(d, "cabinNumber"),
            commissionPct = asInt(d, "commissionPct", 40).coerceIn(0, 100),
            attendance = asEnum(d, "attendance", AttendanceState.ABSENT),
            chair = asEnum(d, "chair", ChairState.OFF_DUTY),
            queueOrderMs = asLong(d, "queueOrderMs"),
            checkedInAtMs = asLong(d, "checkedInAtMs"),
            lastTurnStartedAtMs = asLong(d, "lastTurnStartedAtMs"),
            breakStartedAtMs = asLong(d, "breakStartedAtMs"),
            vacationStartedAtMs = asLong(d, "vacationStartedAtMs"),
            activeJobId = asString(d, "activeJobId"),
            activeCustomerName = asString(d, "activeCustomerName"),
            todayJobs = asInt(d, "todayJobs"),
            todayRevenue = asLong(d, "todayRevenue"),
            todayCommission = asLong(d, "todayCommission")
        )
    }

    fun serviceToMap(
        svc: LocalService,
        ownerUid: String,
        memberUids: List<String>,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val m = linkedMapOf<String, Any?>(
            "ownerUid" to ownerUid,
            "memberUids" to memberUids.distinct().take(30),
            "nameEn" to svc.nameEn.take(60),
            "nameMl" to svc.nameMl.take(60),
            "nameAr" to svc.nameAr.take(60),
            "price" to svc.price.coerceIn(0L, 1_000_000L),
            "durationMin" to svc.durationMin.coerceIn(5, 300),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) m["createdAt"] = FieldValue.serverTimestamp()
        return m.clean()
    }

    fun docToService(doc: DocumentSnapshot): LocalService? {
        val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val nameEn = asString(d, "nameEn")
        if (nameEn.isBlank()) return null
        return LocalService(
            id = doc.id,
            nameEn = nameEn,
            nameMl = asString(d, "nameMl"),
            nameAr = asString(d, "nameAr"),
            price = asLong(d, "price"),
            durationMin = asInt(d, "durationMin", 20).coerceIn(5, 300)
        )
    }

    fun jobToMap(
        job: LocalJob,
        ownerUid: String,
        memberUids: List<String>,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val m = linkedMapOf<String, Any?>(
            "ownerUid" to ownerUid,
            "memberUids" to memberUids.distinct().take(30),
            "customerName" to job.customerName.take(80),
            "note" to job.note.take(200),
            "serviceName" to job.serviceName.take(80),
            "serviceNameAr" to job.serviceNameAr.take(80),
            "serviceNameMl" to job.serviceNameMl.take(80),
            "price" to job.price.coerceIn(0L, 1_000_000L),
            "type" to job.type.name,
            "status" to job.status.name,
            "paymentMethod" to job.paymentMethod.name,
            "assignedStaffId" to job.assignedStaffId.take(64),
            "assignedStaffName" to job.assignedStaffName.take(80),
            "requestedStaffId" to job.requestedStaffId.take(64),
            "scheduledTimeLabel" to job.scheduledTimeLabel.take(40),
            "scheduledDateKey" to job.scheduledDateKey.take(20),
            "customerPhone" to job.customerPhone.take(24),
            "startedAtMs" to job.startedAtMs,
            "completedAtMs" to job.completedAtMs,
            "createdAtMs" to job.createdAtMs,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) m["createdAt"] = FieldValue.serverTimestamp()
        return m.clean()
    }

    fun docToJob(doc: DocumentSnapshot): LocalJob? {
        val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        return LocalJob(
            id = doc.id,
            customerName = asString(d, "customerName", "Walk-In"),
            note = asString(d, "note"),
            serviceName = asString(d, "serviceName", "Haircut"),
            serviceNameAr = asString(d, "serviceNameAr"),
            serviceNameMl = asString(d, "serviceNameMl"),
            price = asLong(d, "price"),
            type = asEnum(d, "type", JobType.WALK_IN),
            status = asEnum(d, "status", JobStatus.WAITING),
            paymentMethod = asEnum(d, "paymentMethod", PayMethod.PENDING),
            assignedStaffId = asString(d, "assignedStaffId"),
            assignedStaffName = asString(d, "assignedStaffName"),
            requestedStaffId = asString(d, "requestedStaffId"),
            scheduledTimeLabel = asString(d, "scheduledTimeLabel"),
            scheduledDateKey = asString(d, "scheduledDateKey"),
            customerPhone = asString(d, "customerPhone"),
            startedAtMs = asLong(d, "startedAtMs"),
            completedAtMs = asLong(d, "completedAtMs"),
            createdAtMs = asLong(d, "createdAtMs", System.currentTimeMillis())
        )
    }

    fun ledgerToMap(
        entry: LocalLedgerEntry,
        ownerUid: String,
        memberUids: List<String>,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val m = linkedMapOf<String, Any?>(
            "ownerUid" to ownerUid,
            "memberUids" to memberUids.distinct().take(30),
            "kind" to entry.kind.name,
            "title" to entry.title.take(120),
            "category" to entry.category.take(60),
            "amount" to entry.amount.coerceIn(0L, 10_000_000L),
            "staffId" to entry.staffId.take(64),
            "staffName" to entry.staffName.take(80),
            "commissionAmount" to entry.commissionAmount.coerceIn(0L, 10_000_000L),
            "paymentMethod" to entry.paymentMethod.name,
            "dateKey" to entry.dateKey.take(20),
            "createdAtMs" to entry.createdAtMs,
            "invoiceNumber" to entry.invoiceNumber.take(40),
            "customerName" to entry.customerName.take(80),
            "serviceNameEn" to entry.serviceNameEn.take(80),
            "serviceNameAr" to entry.serviceNameAr.take(80),
            "serviceNameMl" to entry.serviceNameMl.take(80),
            "subtotalAmount" to entry.subtotalAmount.coerceIn(0L, 10_000_000L),
            "discountAmount" to entry.discountAmount.coerceIn(0L, 10_000_000L),
            "vatPct" to entry.vatPct.coerceIn(0, 30),
            "vatAmount" to entry.vatAmount.coerceIn(0L, 10_000_000L),
            "vatInclusive" to entry.vatInclusive,
            "exactVatAmount" to entry.exactVatAmount,
            "exactTotalAmount" to entry.exactTotalAmount,
            "cashPaid" to entry.cashPaid.coerceIn(0L, 10_000_000L),
            "cardPaid" to entry.cardPaid.coerceIn(0L, 10_000_000L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) m["createdAt"] = FieldValue.serverTimestamp()
        return m.clean()
    }

    fun docToLedger(doc: DocumentSnapshot): LocalLedgerEntry? {
        val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val amt = asLong(d, "amount")
        return LocalLedgerEntry(
            id = doc.id,
            kind = asEnum(d, "kind", LedgerKind.INCOME),
            title = asString(d, "title"),
            category = asString(d, "category", "General"),
            amount = amt,
            staffId = asString(d, "staffId"),
            staffName = asString(d, "staffName"),
            commissionAmount = asLong(d, "commissionAmount"),
            paymentMethod = asEnum(d, "paymentMethod", PayMethod.CASH),
            dateKey = asString(d, "dateKey"),
            createdAtMs = asLong(d, "createdAtMs", System.currentTimeMillis()),
            invoiceNumber = asString(d, "invoiceNumber"),
            customerName = asString(d, "customerName"),
            serviceNameEn = asString(d, "serviceNameEn"),
            serviceNameAr = asString(d, "serviceNameAr"),
            serviceNameMl = asString(d, "serviceNameMl"),
            subtotalAmount = asLong(d, "subtotalAmount", amt),
            discountAmount = asLong(d, "discountAmount"),
            vatPct = asInt(d, "vatPct"),
            vatAmount = asLong(d, "vatAmount"),
            vatInclusive = asBool(d, "vatInclusive", false),
            exactVatAmount = asDouble(d, "exactVatAmount"),
            exactTotalAmount = asDouble(d, "exactTotalAmount"),
            cashPaid = asLong(d, "cashPaid"),
            cardPaid = asLong(d, "cardPaid")
        )
    }

    fun alertToMap(
        alert: LocalAlert,
        ownerUid: String,
        memberUids: List<String>,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val m = linkedMapOf<String, Any?>(
            "ownerUid" to ownerUid,
            "memberUids" to memberUids.distinct().take(30),
            "targetStaffId" to alert.targetStaffId.take(64),
            "targetStaffName" to alert.targetStaffName.take(80),
            "kind" to alert.kind.name,
            "titleEn" to alert.titleEn.take(120),
            "messageEn" to alert.messageEn.take(300),
            "titleMl" to alert.titleMl.take(120),
            "messageMl" to alert.messageMl.take(300),
            "acknowledged" to alert.acknowledged,
            "createdAtMs" to alert.createdAtMs,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) m["createdAt"] = FieldValue.serverTimestamp()
        return m.clean()
    }

    fun docToAlert(doc: DocumentSnapshot): LocalAlert? {
        val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        return LocalAlert(
            id = doc.id,
            targetStaffId = asString(d, "targetStaffId"),
            targetStaffName = asString(d, "targetStaffName"),
            kind = asEnum(d, "kind", AlertKind.YOUR_TURN),
            titleEn = asString(d, "titleEn"),
            messageEn = asString(d, "messageEn"),
            titleMl = asString(d, "titleMl"),
            messageMl = asString(d, "messageMl"),
            acknowledged = asBool(d, "acknowledged"),
            createdAtMs = asLong(d, "createdAtMs", System.currentTimeMillis())
        )
    }

    fun leaveToMap(
        rec: LocalLeaveRecord,
        ownerUid: String,
        memberUids: List<String>,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val m = linkedMapOf<String, Any?>(
            "ownerUid" to ownerUid,
            "memberUids" to memberUids.distinct().take(30),
            "staffId" to rec.staffId.take(64),
            "staffName" to rec.staffName.take(80),
            "dateKey" to rec.dateKey.take(20),
            "leaveType" to rec.leaveType.name,
            "reason" to rec.reason.take(120),
            "createdAtMs" to rec.createdAtMs,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) m["createdAt"] = FieldValue.serverTimestamp()
        return m.clean()
    }

    fun docToLeave(doc: DocumentSnapshot): LocalLeaveRecord? {
        val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        return LocalLeaveRecord(
            id = doc.id,
            staffId = asString(d, "staffId"),
            staffName = asString(d, "staffName"),
            dateKey = asString(d, "dateKey"),
            leaveType = asEnum(d, "leaveType", LeaveType.FULL_DAY),
            reason = asString(d, "reason"),
            createdAtMs = asLong(d, "createdAtMs", System.currentTimeMillis())
        )
    }

    fun cashMovementToMap(
        mv: LocalCashMovement,
        ownerUid: String,
        memberUids: List<String>,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val m = linkedMapOf<String, Any?>(
            "ownerUid" to ownerUid,
            "memberUids" to memberUids.distinct().take(30),
            "dateKey" to mv.dateKey.take(20),
            "kind" to mv.kind.name,
            "amount" to mv.amount.coerceIn(1L, 10_000_000L),
            "note" to mv.note.take(120),
            "createdAtMs" to mv.createdAtMs,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) m["createdAt"] = FieldValue.serverTimestamp()
        return m.clean()
    }

    fun docToCashMovement(doc: DocumentSnapshot): LocalCashMovement? {
        val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        return LocalCashMovement(
            id = doc.id,
            dateKey = asString(d, "dateKey"),
            kind = asEnum(d, "kind", CashMovementKind.OUT),
            amount = asLong(d, "amount"),
            note = asString(d, "note"),
            createdAtMs = asLong(d, "createdAtMs", System.currentTimeMillis())
        )
    }

    fun openingCashToMap(
        dateKey: String,
        amount: Long,
        ownerUid: String,
        memberUids: List<String>,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val m = linkedMapOf<String, Any?>(
            "ownerUid" to ownerUid,
            "memberUids" to memberUids.distinct().take(30),
            "dateKey" to dateKey.take(20),
            "amount" to amount.coerceIn(0L, 10_000_000L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) m["createdAt"] = FieldValue.serverTimestamp()
        return m.clean()
    }

    fun docToOpeningCash(doc: DocumentSnapshot): Pair<String, Long>? {
        val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val key = asString(d, "dateKey", doc.id)
        if (key.isBlank()) return null
        return key to asLong(d, "amount")
    }
}
