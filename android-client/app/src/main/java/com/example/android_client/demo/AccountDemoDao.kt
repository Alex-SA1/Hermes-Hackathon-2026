package com.example.android_client.demo

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.android_client.apps.AppClass
import com.example.android_client.apps.TrackedApp
import com.example.android_client.dashboard.ProgressAction
import com.example.android_client.detection.AppSession
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.reflection.CheckIn
import com.example.android_client.reflection.JournalEntry

/** All demo account writes stay behind this repository's Room transaction. */
@Dao
interface AccountDemoDao {
    @Query("SELECT COUNT(*) FROM pattern_events WHERE ruleVersion = :ruleVersion")
    suspend fun eventCount(ruleVersion: String): Int

    @Query("SELECT DISTINCT appId FROM pattern_events WHERE ruleVersion = :ruleVersion")
    suspend fun appIdsForRule(ruleVersion: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertApps(apps: List<TrackedApp>)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClasses(classes: List<AppClass>)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvents(events: List<PatternEvent>)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvent(event: PatternEvent)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSessions(sessions: List<AppSession>)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertActions(actions: List<ProgressAction>)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCheckIns(checkIns: List<CheckIn>)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertJournal(entries: List<JournalEntry>)

    @Query("DELETE FROM progress_actions WHERE id IN (:ids) OR patternEventId IN (SELECT id FROM pattern_events WHERE ruleVersion = :ruleVersion)")
    suspend fun deleteActions(ids: List<String>, ruleVersion: String)
    @Query("DELETE FROM check_ins WHERE id IN (:ids) OR patternEventId IN (SELECT id FROM pattern_events WHERE ruleVersion = :ruleVersion)")
    suspend fun deleteCheckIns(ids: List<String>, ruleVersion: String)
    @Query("DELETE FROM journal_entries WHERE id IN (:ids)")
    suspend fun deleteJournal(ids: List<String>)
    @Query("DELETE FROM pattern_events WHERE ruleVersion = :ruleVersion")
    suspend fun deleteEvents(ruleVersion: String)
    @Query("DELETE FROM apps WHERE id IN (:ids) AND NOT EXISTS (SELECT 1 FROM pattern_events WHERE appId = apps.id)")
    suspend fun deleteApps(ids: List<String>)

    @Query("DELETE FROM apps WHERE id IN (:ids) AND NOT EXISTS (SELECT 1 FROM pattern_events WHERE appId = apps.id) AND NOT EXISTS (SELECT 1 FROM app_classes WHERE appId = apps.id AND source = 'USER')")
    suspend fun deleteUnreferencedDemoApps(ids: List<String>)
}
