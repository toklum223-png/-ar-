package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceEntity
import com.example.data.AttendanceReportItem
import com.example.data.DatabaseProvider
import com.example.data.EmployeeEntity
import com.example.data.EmployeeWithRoute
import com.example.data.RouteEntity
import com.example.util.PdfHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DatabaseProvider.getRepository(application)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    // App Navigation state (Local State-Based)
    private val _currentScreen = MutableStateFlow<Screen>(Screen.Attendance)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    fun navigateTo(screen: Screen) {
        _currentScreen.value = screen
    }

    // --- ROUTES STATE ---
    val routes: StateFlow<List<RouteEntity>> = repository.allRoutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _editingRoute = MutableStateFlow<RouteEntity?>(null)
    val editingRoute: StateFlow<RouteEntity?> = _editingRoute.asStateFlow()

    // Route Form Fields
    val routeNameInput = MutableStateFlow("")
    val driverNameInput = MutableStateFlow("")
    val driverPhoneInput = MutableStateFlow("")
    val plateInput = MutableStateFlow("")

    fun setEditingRoute(route: RouteEntity?) {
        _editingRoute.value = route
        if (route != null) {
            routeNameInput.value = route.name
            driverNameInput.value = route.driverName
            driverPhoneInput.value = route.driverPhone
            plateInput.value = route.plate
        } else {
            clearRouteForm()
        }
    }

    private fun clearRouteForm() {
        routeNameInput.value = ""
        driverNameInput.value = ""
        driverPhoneInput.value = ""
        plateInput.value = ""
    }

    fun saveRoute() {
        viewModelScope.launch {
            val name = routeNameInput.value.trim()
            val driver = driverNameInput.value.trim()
            val phone = driverPhoneInput.value.trim()
            val plate = plateInput.value.trim()

            if (name.isEmpty() || driver.isEmpty() || phone.isEmpty() || plate.isEmpty()) {
                Toast.makeText(getApplication(), "Lütfen tüm alanları doldurun.", Toast.LENGTH_SHORT).show()
                return@launch
            }

            val route = _editingRoute.value?.copy(
                name = name,
                driverName = driver,
                driverPhone = phone,
                plate = plate
            ) ?: RouteEntity(
                name = name,
                driverName = driver,
                driverPhone = phone,
                plate = plate
            )

            repository.saveRoute(route)
            Toast.makeText(getApplication(), "Güzergah başarıyla kaydedildi.", Toast.LENGTH_SHORT).show()
            clearRouteForm()
            _editingRoute.value = null
        }
    }

    fun deleteRoute(id: Int) {
        viewModelScope.launch {
            try {
                repository.deleteRoute(id)
                Toast.makeText(getApplication(), "Güzergah silindi.", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(getApplication(), "Silme hatası: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }


    // --- EMPLOYEES STATE ---
    val employees: StateFlow<List<EmployeeWithRoute>> = repository.employeesWithRoute
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _editingEmployee = MutableStateFlow<EmployeeEntity?>(null)
    val editingEmployee: StateFlow<EmployeeEntity?> = _editingEmployee.asStateFlow()

    // Employee Form Fields
    val employeeNameInput = MutableStateFlow("")
    val employeePhoneInput = MutableStateFlow("")
    val employeeRouteIdInput = MutableStateFlow<Int?>(null)
    val employeeProfessionInput = MutableStateFlow("")

    fun setEditingEmployee(employee: EmployeeEntity?) {
        _editingEmployee.value = employee
        if (employee != null) {
            employeeNameInput.value = employee.name
            employeePhoneInput.value = employee.phone
            employeeRouteIdInput.value = employee.routeId
            employeeProfessionInput.value = employee.profession
        } else {
            clearEmployeeForm()
        }
    }

    private fun clearEmployeeForm() {
        employeeNameInput.value = ""
        employeePhoneInput.value = ""
        employeeRouteIdInput.value = null
        employeeProfessionInput.value = ""
    }

    fun saveEmployee() {
        viewModelScope.launch {
            val name = employeeNameInput.value.trim()
            val phone = employeePhoneInput.value.trim()
            val routeId = employeeRouteIdInput.value
            val profession = employeeProfessionInput.value.trim()

            if (name.isEmpty() || phone.isEmpty() || routeId == null || profession.isEmpty()) {
                Toast.makeText(getApplication(), "Lütfen tüm alanları doldurun.", Toast.LENGTH_SHORT).show()
                return@launch
            }

            val emp = _editingEmployee.value?.copy(
                name = name,
                phone = phone,
                routeId = routeId,
                profession = profession
            ) ?: EmployeeEntity(
                name = name,
                phone = phone,
                routeId = routeId,
                profession = profession
            )

            repository.saveEmployee(emp)
            Toast.makeText(getApplication(), "İşçi başarıyla kaydedildi.", Toast.LENGTH_SHORT).show()
            clearEmployeeForm()
            _editingEmployee.value = null
        }
    }

    fun deleteEmployee(id: Int) {
        viewModelScope.launch {
            repository.deleteEmployee(id)
            Toast.makeText(getApplication(), "İşçi silindi.", Toast.LENGTH_SHORT).show()
        }
    }


    // --- ATTENDANCE STATE ---
    private val _selectedDate = MutableStateFlow(dateFormat.format(Date()))
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    // Current states for each employee in the selected date's attendance sheet
    // It's a map of employeeId to status string
    private val _attendanceSheet = MutableStateFlow<Map<Int, String>>(emptyMap())
    val attendanceSheet: StateFlow<Map<Int, String>> = _attendanceSheet.asStateFlow()

    init {
        // Collect attendance for the selected date whenever it changes, and merge it with active employees list
        viewModelScope.launch {
            _selectedDate.collect { date ->
                loadAttendanceForDate(date)
            }
        }
    }

    private fun loadAttendanceForDate(date: String) {
        viewModelScope.launch {
            repository.getAttendanceForDate(date).collect { list ->
                val currentMap = list.associate { it.employeeId to it.status }
                _attendanceSheet.value = currentMap
            }
        }
    }

    fun updateAttendanceStatus(employeeId: Int, status: String) {
        val updated = _attendanceSheet.value.toMutableMap()
        updated[employeeId] = status
        _attendanceSheet.value = updated
    }

    fun saveAttendance() {
        viewModelScope.launch {
            val date = _selectedDate.value
            val listToSave = mutableListOf<AttendanceEntity>()
            
            // For all current employees, save their status. If no status was set, default to "Geldi".
            val currentEmployees = employees.value
            if (currentEmployees.isEmpty()) {
                Toast.makeText(getApplication(), "Kayıtlı işçi bulunmamaktadır.", Toast.LENGTH_SHORT).show()
                return@launch
            }

            currentEmployees.forEach { emp ->
                val status = _attendanceSheet.value[emp.employeeId] ?: "Geldi"
                listToSave.add(
                    AttendanceEntity(
                        date = date,
                        employeeId = emp.employeeId,
                        status = status
                    )
                )
            }

            repository.saveAllAttendance(listToSave)
            Toast.makeText(getApplication(), "Yoklama başarıyla kaydedildi.", Toast.LENGTH_SHORT).show()
        }
    }

    fun changeDateByDays(days: Int) {
        val cal = Calendar.getInstance()
        try {
            val parsedDate = dateFormat.parse(_selectedDate.value)
            if (parsedDate != null) {
                cal.time = parsedDate
            }
        } catch (e: Exception) {
            // fallback
        }
        cal.add(Calendar.DAY_OF_YEAR, days)
        _selectedDate.value = dateFormat.format(cal.time)
    }

    fun setSelectedDate(dateStr: String) {
        _selectedDate.value = dateStr
    }


    // --- REPORTS STATE ---
    val reportStartDate = MutableStateFlow(dateFormat.format(Date()))
    val reportEndDate = MutableStateFlow(dateFormat.format(Date()))

    // Checkbox states for 5 options
    val filterGeldi = MutableStateFlow(true)
    val filterIzinli = MutableStateFlow(true)
    val filterKendisiGitti = MutableStateFlow(true)
    val filterKendisiGeldi = MutableStateFlow(true)
    val filterKendisiGidipGeldi = MutableStateFlow(true)

    data class ReportFilters(
        val geldi: Boolean,
        val izinli: Boolean,
        val kendisiGitti: Boolean,
        val kendisiGeldi: Boolean,
        val kendisiGidipGeldi: Boolean
    )

    private val filtersFlow = combine(
        filterGeldi,
        filterIzinli,
        filterKendisiGitti,
        filterKendisiGeldi,
        filterKendisiGidipGeldi
    ) { array ->
        ReportFilters(
            geldi = array[0],
            izinli = array[1],
            kendisiGitti = array[2],
            kendisiGeldi = array[3],
            kendisiGidipGeldi = array[4]
        )
    }

    // Raw report query results based on dates
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val rawReportItems: StateFlow<List<AttendanceReportItem>> = combine(
        reportStartDate,
        reportEndDate
    ) { start, end ->
        start to end
    }.flatMapLatest { (start, end) ->
        repository.getAttendanceReport(start, end)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtered report items based on status check boxes
    val filteredReportItems: StateFlow<List<AttendanceReportItem>> = combine(
        rawReportItems,
        filtersFlow
    ) { list, filters ->
        list.filter { item ->
            when (item.status) {
                "Geldi" -> filters.geldi
                "İzinli" -> filters.izinli
                "Kendisi Gitti" -> filters.kendisiGitti
                "Kendisi Geldi" -> filters.kendisiGeldi
                "Kendisi Gidip Geldi" -> filters.kendisiGidipGeldi
                else -> true
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Export report and share/print PDF
    fun printReport(context: Context) {
        val items = filteredReportItems.value
        val start = reportStartDate.value
        val end = reportEndDate.value

        val pdfFile = PdfHelper.generateReportPdf(context, items, start, end)
        if (pdfFile != null) {
            val authority = "${context.packageName}.fileprovider"
            val uri: Uri = FileProvider.getUriForFile(context, authority, pdfFile)

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Raporu Paylaş / Yazdır"))
        } else {
            Toast.makeText(context, "PDF oluşturulamadı.", Toast.LENGTH_SHORT).show()
        }
    }

    fun saveReportAsPdf(context: Context) {
        val items = filteredReportItems.value
        val start = reportStartDate.value
        val end = reportEndDate.value

        val pdfFile = PdfHelper.generateReportPdf(context, items, start, end)
        if (pdfFile != null) {
            Toast.makeText(context, "PDF başarıyla kaydedildi:\n${pdfFile.absolutePath}", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(context, "PDF kaydedilemedi.", Toast.LENGTH_SHORT).show()
        }
    }
}

sealed class Screen {
    object Attendance : Screen()
    object Routes : Screen()
    object Employees : Screen()
    object Reports : Screen()
}
