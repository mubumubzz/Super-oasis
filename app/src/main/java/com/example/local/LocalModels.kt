package com.example.local

enum class UserRole { ADMIN, STYLIST }
enum class AttendanceState { PRESENT, BREAK, ABSENT, VACATION }
enum class ChairState { FREE, BUSY, OFF_DUTY }
enum class JobType { WALK_IN, REGULAR, APPOINTMENT }
enum class JobStatus { WAITING, IN_PROGRESS, COMPLETED, CANCELLED }
enum class PayMethod { PENDING, CASH, CARD, SPLIT }
enum class LedgerKind { INCOME, EXPENSE }
enum class AlertKind { YOUR_TURN, REGULAR_ASSIGNED, JOB_DONE }
enum class LeaveType { FULL_DAY, HALF_DAY, SICK, EMERGENCY, VACATION }

data class SalonConfig(
    val salonName: String = "Super Oasis Group",
    val salonNameAr: String = "مجموعة سوبر اوايسيس",
    val salonPhone: String = "",
    val salonAddressEn: String = "",
    val salonAddressAr: String = "",
    val vatNumber: String = "",
    val vatPct: Int = 5,
    val vatInclusive: Boolean = false,
    val nextInvoiceNo: Int = 1004,
    val defaultCommissionPct: Int = 40,
    val currencySymbol: String = "AED ",
    val language: String = "ml",
    val darkTheme: Boolean = false,
    val notifyAllTurnsForAdmin: Boolean = true,
    val geofenceEnabled: Boolean = false,
    val shopLatitude: Double = 0.0,
    val shopLongitude: Double = 0.0,
    val geofenceRadiusMeters: Int = 10
) {
    val hasShopLocation: Boolean
        get() = geofenceEnabled && (shopLatitude != 0.0 || shopLongitude != 0.0)
}

data class LocalAccount(
    val id: String,
    val username: String,
    val passwordSalt: String,
    val passwordHash: String,
    val role: UserRole,
    val displayName: String,
    val specialty: String = "",
    val cabinNumber: String = "",
    val commissionPct: Int = 40,
    val attendance: AttendanceState = AttendanceState.ABSENT,
    val chair: ChairState = ChairState.OFF_DUTY,
    val queueOrderMs: Long = 0L,
    val checkedInAtMs: Long = 0L,
    val lastTurnStartedAtMs: Long = 0L,
    val breakStartedAtMs: Long = 0L,
    val vacationStartedAtMs: Long = 0L,
    val activeJobId: String = "",
    val activeCustomerName: String = "",
    val todayJobs: Int = 0,
    val todayRevenue: Long = 0L,
    val todayCommission: Long = 0L
)

data class LocalService(
    val id: String,
    val nameEn: String,
    val nameMl: String,
    val nameAr: String = "",
    val price: Long,
    val durationMin: Int
)

data class LocalJob(
    val id: String,
    val customerName: String,
    val note: String = "",
    val serviceName: String,
    val serviceNameAr: String = "",
    val serviceNameMl: String = "",
    val price: Long,
    val type: JobType,
    val status: JobStatus,
    val paymentMethod: PayMethod = PayMethod.PENDING,
    val assignedStaffId: String = "",
    val assignedStaffName: String = "",
    val requestedStaffId: String = "",
    val scheduledTimeLabel: String = "",
    val scheduledDateKey: String = "",
    val customerPhone: String = "",
    val startedAtMs: Long = 0L,
    val completedAtMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class LocalLedgerEntry(
    val id: String,
    val kind: LedgerKind,
    val title: String,
    val category: String,
    val amount: Long,
    val staffId: String = "",
    val staffName: String = "",
    val commissionAmount: Long = 0L,
    val paymentMethod: PayMethod = PayMethod.CASH,
    val dateKey: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val invoiceNumber: String = "",
    val customerName: String = "",
    val serviceNameEn: String = "",
    val serviceNameAr: String = "",
    val serviceNameMl: String = "",
    val subtotalAmount: Long = 0L,
    val discountAmount: Long = 0L,
    val vatPct: Int = 0,
    val vatAmount: Long = 0L,
    val vatInclusive: Boolean = false,
    val exactVatAmount: Double = 0.0,
    val exactTotalAmount: Double = 0.0,
    val cashPaid: Long = 0L,
    val cardPaid: Long = 0L
)

data class LocalAlert(
    val id: String,
    val targetStaffId: String,
    val targetStaffName: String,
    val kind: AlertKind,
    val titleEn: String,
    val messageEn: String,
    val titleMl: String,
    val messageMl: String,
    val acknowledged: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class LocalLeaveRecord(
    val id: String,
    val staffId: String,
    val staffName: String,
    val dateKey: String,
    val leaveType: LeaveType = LeaveType.FULL_DAY,
    val reason: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class CashMovementKind { IN, OUT }

data class LocalCashMovement(
    val id: String,
    val dateKey: String,
    val kind: CashMovementKind,
    val amount: Long,
    val note: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class DailyCashSummary(
    val dateKey: String,
    val totalSales: Long = 0L,
    val cashSales: Long = 0L,
    val cardSales: Long = 0L,
    val cashExpenses: Long = 0L,
    val cardExpenses: Long = 0L,
    val openingCash: Long = 0L,
    val hasExplicitOpening: Boolean = false,
    val manualCashIn: Long = 0L,
    val manualCashOut: Long = 0L,
    val expectedClosingCash: Long = 0L,
    val jobCount: Int = 0,
    val movements: List<LocalCashMovement> = emptyList()
)

enum class AccountingRange { TODAY, MONTH, ALL }

data class AccountsSummary(
    val totalIncome: Long = 0L,
    val totalExpenses: Long = 0L,
    val totalCommissions: Long = 0L,
    val companyShare: Long = 0L,
    val netProfit: Long = 0L,
    val jobCount: Int = 0,
    val cashTotal: Long = 0L,
    val cardTotal: Long = 0L,
    val staffTotals: List<Pair<String, Pair<Long, Long>>> = emptyList(),
    val entries: List<LocalLedgerEntry> = emptyList()
)
