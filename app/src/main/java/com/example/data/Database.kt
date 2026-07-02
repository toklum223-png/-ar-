package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RouteDao {
    @Query("SELECT * FROM routes ORDER BY name ASC")
    fun getAllRoutes(): Flow<List<RouteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoute(route: RouteEntity)

    @Query("DELETE FROM routes WHERE id = :id")
    suspend fun deleteRouteById(id: Int)
}

@Dao
interface EmployeeDao {
    @Query("SELECT * FROM employees ORDER BY name ASC")
    fun getAllEmployees(): Flow<List<EmployeeEntity>>

    @Query("""
        SELECT 
            e.id as employeeId, 
            e.name as employeeName, 
            e.phone as employeePhone, 
            e.routeId as routeId, 
            e.profession as employeeProfession,
            r.name as routeName,
            r.driverName as driverName,
            r.driverPhone as driverPhone,
            r.plate as plate
        FROM employees e
        LEFT JOIN routes r ON e.routeId = r.id
        ORDER BY e.name ASC
    """)
    fun getEmployeesWithRoute(): Flow<List<EmployeeWithRoute>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmployee(employee: EmployeeEntity)

    @Query("DELETE FROM employees WHERE id = :id")
    suspend fun deleteEmployeeById(id: Int)
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance WHERE date = :date")
    fun getAttendanceForDate(date: String): Flow<List<AttendanceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(attendance: AttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllAttendance(attendances: List<AttendanceEntity>)

    @Query("""
        SELECT 
            a.date as date,
            a.status as status,
            e.id as employeeId,
            e.name as employeeName,
            e.phone as employeePhone,
            e.profession as employeeProfession,
            r.name as routeName,
            r.driverName as driverName,
            r.driverPhone as driverPhone,
            r.plate as plate
        FROM attendance a
        INNER JOIN employees e ON a.employeeId = e.id
        LEFT JOIN routes r ON e.routeId = r.id
        WHERE a.date >= :startDate AND a.date <= :endDate
        ORDER BY a.date DESC, e.name ASC
    """)
    fun getAttendanceReport(startDate: String, endDate: String): Flow<List<AttendanceReportItem>>
}

@Database(
    entities = [RouteEntity::class, EmployeeEntity::class, AttendanceEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun routeDao(): RouteDao
    abstract fun employeeDao(): EmployeeDao
    abstract fun attendanceDao(): AttendanceDao
}
