package com.glass.timetable.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.glass.timetable.data.CourseRepository
import com.glass.timetable.data.entity.Course
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TimetableViewModel(app: Application, private val repository: CourseRepository) :
    AndroidViewModel(app) {

    val courses: StateFlow<List<Course>> = repository.observeCourses()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun save(course: Course) = viewModelScope.launch {
        repository.save(course)
    }

    fun delete(course: Course) = viewModelScope.launch {
        repository.delete(course)
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            return TimetableViewModel(app, CourseRepository.get(app)) as T
        }
    }
}
