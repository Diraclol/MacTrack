package com.dirac.mactrack.data.repository

import com.dirac.mactrack.data.dao.GoalDao
import com.dirac.mactrack.data.entity.Goal
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId

class GoalRepository(private val goalDao: GoalDao) {
    fun getLatestGoal(): Flow<Goal?> = goalDao.getLatest()
    fun getGoalForDate(date: LocalDate): Flow<Goal?> = goalDao.getBefore(
        date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    )
    suspend fun saveGoal(goal: Goal) = goalDao.upsert(goal)
}
