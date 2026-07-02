package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(tableName = "routes")
data class RouteEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,         // Güzergah adı
    val driverName: String,   // Şoför adı soyadı
    val driverPhone: String,  // Cep telefonu
    val plate: String         // Araç plakası
)

@Entity(
    tableName = "employees",
    foreignKeys = [
        ForeignKey(
            entity = RouteEntity::class,
            parentColumns = ["id"],
            childColumns = ["routeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["routeId"])]
)
data class EmployeeEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,         // İşçi adı soyadı
    val phone: String,        // Cep telefonu
    val routeId: Int,         // Güzergah ID bilgisi
    val profession: String     // Meslek
)

@Entity(
    tableName = "attendance",
    primaryKeys = ["date", "employeeId"]
)
data class AttendanceEntity(
    val date: String,         // Yoklama tarihi (Format: YYYY-MM-DD)
    val employeeId: Int,      // İşçi ID
    val status: String        // Geldi, İzinli, Kendisi Gitti, Kendisi Geldi, Kendisi Gidip Geldi
)

data class EmployeeWithRoute(
    val employeeId: Int,
    val employeeName: String,
    val employeePhone: String,
    val routeId: Int,
    val employeeProfession: String,
    val routeName: String?,
    val driverName: String?,
    val driverPhone: String?,
    val plate: String?
)

data class AttendanceReportItem(
    val date: String,
    val status: String,
    val employeeId: Int,
    val employeeName: String,
    val employeePhone: String,
    val employeeProfession: String,
    val routeName: String?,
    val driverName: String?,
    val driverPhone: String?,
    val plate: String?
)
