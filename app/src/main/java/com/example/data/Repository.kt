package com.example.data

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.Flow

class AppRepository(private val db: AppDatabase) {

    // Route Operations
    val allRoutes: Flow<List<RouteEntity>> = db.routeDao().getAllRoutes()

    suspend fun saveRoute(route: RouteEntity) {
        db.routeDao().insertRoute(route)
    }

    suspend fun deleteRoute(id: Int) {
        db.routeDao().deleteRouteById(id)
    }

    // Employee Operations
    val allEmployees: Flow<List<EmployeeEntity>> = db.employeeDao().getAllEmployees()
    val employeesWithRoute: Flow<List<EmployeeWithRoute>> = db.employeeDao().getEmployeesWithRoute()

    suspend fun saveEmployee(employee: EmployeeEntity) {
        db.employeeDao().insertEmployee(employee)
    }

    suspend fun deleteEmployee(id: Int) {
        db.employeeDao().deleteEmployeeById(id)
    }

    // Attendance Operations
    fun getAttendanceForDate(date: String): Flow<List<AttendanceEntity>> {
        return db.attendanceDao().getAttendanceForDate(date)
    }

    suspend fun saveAttendance(attendance: AttendanceEntity) {
        db.attendanceDao().insertAttendance(attendance)
    }

    suspend fun saveAllAttendance(attendances: List<AttendanceEntity>) {
        db.attendanceDao().insertAllAttendance(attendances)
    }

    fun getAttendanceReport(startDate: String, endDate: String): Flow<List<AttendanceReportItem>> {
        return db.attendanceDao().getAttendanceReport(startDate, endDate)
    }
}

object DatabaseProvider {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    fun getDatabase(context: Context): AppDatabase {
        return INSTANCE ?: synchronized(this) {
            val instance = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "shuttle_attendance_db"
            )
            .fallbackToDestructiveMigration() // Simple for development iteration
            .build()
            INSTANCE = instance
            instance
        }
    }

    private var REPOSITORY_INSTANCE: AppRepository? = null

    fun getRepository(context: Context): AppRepository {
        return REPOSITORY_INSTANCE ?: synchronized(this) {
            val repository = AppRepository(getDatabase(context))
            REPOSITORY_INSTANCE = repository
            repository
        }
    }
}
