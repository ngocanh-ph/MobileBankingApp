package com.example.mobilebanking

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.FaceEnrollmentStatus
import com.mavbank.core.model.Role
import com.mavbank.core.model.UserId
import com.mavbank.core.navigation.RootRoute
import com.mavbank.core.navigation.canOpen
import com.mavbank.core.ui.MavTheme
import com.mavbank.domain.security.SecurityGateway
import com.mavbank.domain.security.SecurityService
import com.mavbank.domain.banking.BankingRepository
import com.mavbank.domain.banking.UserRepository
import com.mavbank.domain.banking.MoneyCommandGateway
import com.mavbank.domain.banking.UtilityCatalog
import com.mavbank.domain.branches.BranchGateway
import com.mavbank.domain.security.TransactionAuthPolicy
import com.mavbank.domain.session.SessionRepository
import com.mavbank.domain.officer.OfficerOperations
import com.mavbank.domain.officer.OfficerRepository
import com.mavbank.domain.officer.OfficerBiometricOperations
import com.mavbank.feature.customer.CustomerBanking
import com.mavbank.feature.officer.*
import kotlinx.coroutines.launch

fun attach(activity: ComponentActivity, repository: SessionRepository, security: SecurityGateway, banking: BankingRepository, users: UserRepository, commands: MoneyCommandGateway, catalog: UtilityCatalog, branches: BranchGateway, policy: TransactionAuthPolicy, officers: OfficerRepository) {
    activity.setContent { MavTheme { RootNavigation(repository, security, banking, users, commands, catalog, branches, policy, officers) } }
}

private fun <T> AppResult<T>.label(success: String): String = when (this) {
    is AppResult.Success -> success
    is AppResult.Failure -> when (val e = error) {
        AppError.Unauthorized -> "Không có quyền hoặc thông tin không hợp lệ"
        AppError.Unavailable -> "Chức năng chưa khả dụng"
        is AppError.Unknown -> e.message
    }
}

@Composable
private fun RootNavigation(repository: SessionRepository, security: SecurityGateway, banking: BankingRepository, users: UserRepository, commands: MoneyCommandGateway, catalog: UtilityCatalog, branches: BranchGateway, policy: TransactionAuthPolicy, officers: OfficerRepository) {
    val session by repository.session.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val service = remember(security) { SecurityService(security) }
    val officerOperations = remember(repository, officers) { OfficerOperations(repository, officers) }
    val officerBiometrics = remember(repository, security) { OfficerBiometricOperations(repository, security) }
    var biometricCustomer by remember { mutableStateOf<UserId?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val target = when (session?.role) {
        Role.CUSTOMER -> if (session?.newDevice == true) RootRoute.NEW_DEVICE else RootRoute.CUSTOMER
        Role.OFFICER -> RootRoute.OFFICER
        null -> RootRoute.ENTRY
    }
    LaunchedEffect(target) {
        nav.navigate(target.path) { popUpTo(nav.graph.id) { inclusive = true }; launchSingleTop = true }
        message = null
    }
    fun go(route: RootRoute) {
        if (canOpen(route, session?.role)) { message = null; nav.navigate(route.path) }
    }
    NavHost(navController = nav, startDestination = RootRoute.ENTRY.path) {
        composable(RootRoute.ENTRY.path) {
            LoginPage(onLogin = { email, password -> scope.launch {
                message = repository.login(email, password).label("Đăng nhập thành công")
            } }, error = message)
        }
        composable(RootRoute.NEW_DEVICE.path) {
            SecurityPage("Thiết bị mới", message ?: "Giao dịch trên thiết bị mới cần xác thực khuôn mặt.") {
                if (BuildConfig.FLAVOR == "demo") Button(onClick = { scope.launch { message = repository.trustCurrentDevice().label("Đã xác nhận thiết bị") } }) { Text("Xác nhận thiết bị") }
                Button(onClick = { go(RootRoute.CUSTOMER) }) { Text("Tiếp tục vào tài khoản") }
                TextButton(onClick = { scope.launch { repository.logout() } }) { Text("Đăng xuất") }
            }
        }
        composable(RootRoute.CUSTOMER.path) {
            session?.userId?.let { customerId -> CustomerBanking(customerId, banking, users, commands, catalog, security, policy, session?.newDevice == true, branches,
                onSecurity = { go(RootRoute.SECURITY) }, onLogout = { scope.launch { repository.logout() } }) }
        }
        composable(RootRoute.SECURITY.path) {
            var enabled by remember { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(session?.userId) {
                session?.userId?.let { enabled = (security.settings(it) as? AppResult.Success)?.value?.smartOtpEnabled }
            }
            SecurityPage("Bảo mật và đăng nhập", message) {
                Text("Smart OTP: ${when (enabled) { true -> "Đã bật"; false -> "Chưa thiết lập"; null -> "Chưa xác định" }}")
                Button(onClick = { go(RootRoute.SMART_OTP_SETUP) }) { Text("Thiết lập Smart OTP") }
                Button(onClick = { go(RootRoute.FACE_STATUS) }) { Text("Trạng thái khuôn mặt") }
                TextButton(onClick = { scope.launch { repository.logout() } }) { Text("Đăng xuất") }
            }
        }
        composable(RootRoute.SMART_OTP_SETUP.path) {
            OtpSetupPage(onSave = { pin, confirm -> session?.userId?.let { id -> scope.launch {
                message = service.setupOtp(id, pin, confirm).label("Smart OTP đã được thiết lập")
            } } }, message = message, onBack = { nav.popBackStack() })
        }
        composable(RootRoute.FACE_STATUS.path) {
            val id = session?.userId
            var status by remember { mutableStateOf<FaceEnrollmentStatus?>(null) }
            var identity by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(id) { if (id != null) {
                status = (security.faceStatus(id) as? AppResult.Success)?.value?.status
                identity = (security.identity(id) as? AppResult.Success)?.value?.status?.name
            } }
            SecurityPage("Định danh và khuôn mặt", message) {
                Text("CCCD/eKYC: ${identity ?: "Chưa xác định"}")
                Text("Khuôn mặt: ${status?.name ?: "Chưa xác định"}")
                when (status) {
                    FaceEnrollmentStatus.PENDING -> Button(onClick = { go(RootRoute.FACE_PENDING) }) { Text("Xem yêu cầu đăng ký") }
                    FaceEnrollmentStatus.NOT_ENROLLED, FaceEnrollmentStatus.RE_ENROLL_REQUIRED -> Button(onClick = { go(RootRoute.FACE_ENROLL) }) {
                        Text(if (status == FaceEnrollmentStatus.RE_ENROLL_REQUIRED) "Đăng ký lại" else "Tự đăng ký khuôn mặt")
                    }
                    else -> Unit
                }
                TextButton(onClick = { nav.popBackStack() }) { Text("Quay lại") }
            }
        }
        composable(RootRoute.FACE_PENDING.path) {
            SecurityPage("Đang chờ bạn đăng ký khuôn mặt", message) {
                Text("Bạn có thể tự quét trên điện thoại khi sẵn sàng.")
                Button(onClick = { go(RootRoute.FACE_ENROLL) }) { Text("Bắt đầu quét") }
                TextButton(onClick = { nav.popBackStack() }) { Text("Để sau") }
            }
        }
        composable(RootRoute.FACE_ENROLL.path) {
            SecurityPage("Đăng ký khuôn mặt", message ?: "Cần xác minh khuôn mặt bằng camera trước khi hoàn tất.") {
                Button(onClick = { session?.userId?.let { id -> scope.launch {
                    message = service.startEnrollment(id).label("Sẵn sàng quét khuôn mặt")
                } } }) { Text("Mở quyền đăng ký") }
                if (BuildConfig.FLAVOR == "demo") Button(onClick = { session?.userId?.let { id -> scope.launch {
                    message = security.completeSelfEnrollment(id, "demo-capture-proof").label("Đăng ký khuôn mặt thành công")
                } } }) { Text("Mô phỏng quét khuôn mặt") }
                TextButton(onClick = { nav.popBackStack() }) { Text("Để sau") }
            }
        }
        composable(RootRoute.OFFICER.path) {
            if (session?.role == Role.OFFICER) {
                var name by remember { mutableStateOf("Cán bộ") }
                LaunchedEffect(session?.userId) { session?.userId?.let { id ->
                    name = (users.getUser(id) as? AppResult.Success)?.value?.fullName ?: "Cán bộ"
                } }
                OfficerDashboard(name, navigate = { key ->
                    if (key == "biometrics") biometricCustomer = null
                    go(when (key) {
                    "profile" -> RootRoute.OFFICER_PROFILE; "onboarding" -> RootRoute.OFFICER_ONBOARDING
                    "customers" -> RootRoute.OFFICER_CUSTOMERS; "account" -> RootRoute.OFFICER_ACCOUNT_OPENING
                    "mortgage" -> RootRoute.OFFICER_MORTGAGES; "rates" -> RootRoute.OFFICER_INTEREST_RATES
                    "counter" -> RootRoute.OFFICER_COUNTER; else -> RootRoute.OFFICER_BIOMETRICS
                    })
                }, logout = { scope.launch { repository.logout() } })
            }
        }
        composable(RootRoute.OFFICER_PROFILE.path) {
            if (session?.role == Role.OFFICER) session?.userId?.let { id ->
                var name by remember { mutableStateOf("Cán bộ") }
                LaunchedEffect(id) { name = (users.getUser(id) as? AppResult.Success)?.value?.fullName ?: "Cán bộ" }
                OfficerProfile(name, id, { nav.popBackStack() }, { scope.launch { repository.logout() } })
            }
        }
        composable(RootRoute.OFFICER_ONBOARDING.path) { if (session?.role == Role.OFFICER)
            OfficerOnboarding(officerOperations, { nav.popBackStack() }, { id -> biometricCustomer = id; go(RootRoute.OFFICER_BIOMETRICS) }) }
        composable(RootRoute.OFFICER_CUSTOMERS.path) { if (session?.role == Role.OFFICER)
            OfficerCustomers(officerOperations) { nav.popBackStack() } }
        composable(RootRoute.OFFICER_ACCOUNT_OPENING.path) { if (session?.role == Role.OFFICER)
            OfficerAccountOpening(officerOperations) { nav.popBackStack() } }
        composable(RootRoute.OFFICER_MORTGAGES.path) { if (session?.role == Role.OFFICER)
            OfficerMortgage(officerOperations) { nav.popBackStack() } }
        composable(RootRoute.OFFICER_INTEREST_RATES.path) { if (session?.role == Role.OFFICER)
            OfficerInterestRates(officerOperations) { nav.popBackStack() } }
        composable(RootRoute.OFFICER_COUNTER.path) { if (session?.role == Role.OFFICER)
            OfficerCounter(officerOperations) { nav.popBackStack() } }
        composable(RootRoute.OFFICER_BIOMETRICS.path) { if (session?.role == Role.OFFICER)
            OfficerBiometrics(officerBiometrics, biometricCustomer, BuildConfig.FLAVOR == "demo") { nav.popBackStack() } }
    }
}
