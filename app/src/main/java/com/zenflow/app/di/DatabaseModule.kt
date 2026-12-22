package com.zenflow.app.di

import com.zenflow.app.data.local.ZenFlowDatabase
import com.zenflow.app.data.local.ZenFlowDatabaseFactory
import com.zenflow.app.data.local.dao.GoalDao
import com.zenflow.app.data.local.dao.HabitDao
import com.zenflow.app.data.local.dao.JournalDao
import com.zenflow.app.data.local.dao.MajorTodoDao
import com.zenflow.app.data.local.dao.PomodoroDao
import com.zenflow.app.data.local.dao.ReminderDao
import com.zenflow.app.data.local.dao.RoutineDao
import com.zenflow.app.data.local.dao.StudyDao
import com.zenflow.app.data.local.dao.TimeBlockDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideZenFlowDatabase(factory: ZenFlowDatabaseFactory): ZenFlowDatabase = factory.get()

    @Provides fun provideHabitDao(db: ZenFlowDatabase): HabitDao = db.habitDao()
    @Provides fun provideGoalDao(db: ZenFlowDatabase): GoalDao = db.goalDao()
    @Provides fun provideMajorTodoDao(db: ZenFlowDatabase): MajorTodoDao = db.majorTodoDao()
    @Provides fun provideRoutineDao(db: ZenFlowDatabase): RoutineDao = db.routineDao()
    @Provides fun provideStudyDao(db: ZenFlowDatabase): StudyDao = db.studyDao()
    @Provides fun provideJournalDao(db: ZenFlowDatabase): JournalDao = db.journalDao()
    @Provides fun providePomodoroDao(db: ZenFlowDatabase): PomodoroDao = db.pomodoroDao()
    @Provides fun provideTimeBlockDao(db: ZenFlowDatabase): TimeBlockDao = db.timeBlockDao()
    @Provides fun provideReminderDao(db: ZenFlowDatabase): ReminderDao = db.reminderDao()
}
