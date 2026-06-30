package com.fokusflow.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import com.fokusflow.app.domain.models.*
import com.fokusflow.app.data.repository.*
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import android.util.Log
import com.google.gson.Gson
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import com.fokusflow.app.domain.models.TimelineEntry
import java.time.LocalDate

class TodayOverviewViewModel : ViewModel(), KoinComponent {
    private val focusRepository: FocusRepository by inject()
    private val goalsRepository: GoalsRepository by inject()
    private val reflectionsRepository: ReflectionsRepository by inject()
    private val preferencesRepository: PreferencesRepository by inject()
    
    // Today's date in YYYY-MM-DD format (like Frontend does)
    private val todayDate: String by lazy {
        val now = LocalDate.now()
        String.format("%04d-%02d-%02d", now.year, now.monthValue, now.dayOfMonth)
    }
    
    // State
    private val _userName = MutableStateFlow("User")
    val userName = _userName.asStateFlow()
    
    private val _dayGoals = MutableStateFlow<List<DayGoal>>(emptyList())
    val dayGoals = _dayGoals.asStateFlow()
    
    private val _currentFocusBlock = MutableStateFlow<FocusBlock?>(null)
    val currentFocusBlock = _currentFocusBlock.asStateFlow()
    
    private val _todayReflections = MutableStateFlow<List<Reflection>>(emptyList())
    val todayReflections = _todayReflections.asStateFlow()
    
    private val _dayReview = MutableStateFlow<DayReview>(DayReview())
    val dayReview = _dayReview.asStateFlow()

    private val _dayTimeline = MutableStateFlow<List<TimelineEntry>>(emptyList())
    val dayTimeline = _dayTimeline.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()
    
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    
    // UI State
    private val _showAddGoalModal = MutableStateFlow(false)
    val showAddGoalModal = _showAddGoalModal.asStateFlow()
    
    private val _newGoalTitle = MutableStateFlow("")
    val newGoalTitle = _newGoalTitle.asStateFlow()
    
    private val _showReflectionForm = MutableStateFlow(false)
    val showReflectionForm = _showReflectionForm.asStateFlow()
    
    private val _reflectionScore = MutableStateFlow(5)
    val reflectionScore = _reflectionScore.asStateFlow()
    
    private val _reflectionNote = MutableStateFlow("")
    val reflectionNote = _reflectionNote.asStateFlow()
    
    private val _isAuthenticated = MutableStateFlow(false)
    val isAuthenticated = _isAuthenticated.asStateFlow()
    
    private var isLoadingData = false
    
    init {
        // Don't load data automatically - wait for explicit call after auth check
        checkAuthAndLoadData()
    }
    
    private fun checkAuthAndLoadData() {
        viewModelScope.launch {
            try {
                val authRepository: AuthRepository by inject()
                _isAuthenticated.value = authRepository.isLoggedIn()
                
                if (_isAuthenticated.value) {
                    loadTodayData()
                } else {
                    Log.w("TodayOverviewViewModel", "User not authenticated, skipping data load")
                }
            } catch (e: Exception) {
                Log.e("TodayOverviewViewModel", "Auth check failed", e)
                _isAuthenticated.value = false
            }
        }
    }
    
    fun loadTodayData() {
        // Prevent multiple simultaneous loads
        if (isLoadingData) {
            Log.d("TodayOverviewViewModel", "Load already in progress, skipping")
            return
        }
        
        isLoadingData = true
        _isLoading.value = true
        try {
            // Load preferences
            preferencesRepository.getMyPreferences()
                .onEach { prefs ->
                    _userName.value = prefs.name
                    try { Log.i("VM/getMyPreferences", Gson().toJson(prefs)) } catch (e: Exception) { Log.i("VM/getMyPreferences", prefs.toString()) }
                }
                .catch { e -> _error.value = e.message }
                .launchIn(viewModelScope)
            
            // Load goals (Android-specific endpoint)
            goalsRepository.getDailyGoalsAndroid()
                .onEach { goals ->
                    _dayGoals.value = goals
                    try { Log.i("VM/getDailyGoalsAndroid", Gson().toJson(goals)) } catch (e: Exception) { Log.i("VM/getDailyGoalsAndroid", goals.toString()) }
                }
                .catch { e -> _error.value = e.message }
                .launchIn(viewModelScope)
            
            // Load current focus block (Android-specific endpoint)
            focusRepository.getCurrentFocusBlockAndroid()
                .onEach { block ->
                    _currentFocusBlock.value = block
                    try { Log.i("VM/getCurrentFocusBlockAndroid", Gson().toJson(block)) } catch (e: Exception) { Log.i("VM/getCurrentFocusBlockAndroid", block?.toString() ?: "null") }
                }
                .catch { e -> _error.value = e.message }
                .launchIn(viewModelScope)

            // Load today's focus blocks for timeline
            focusRepository.getBlocks()
                .onEach { blocks ->
                    try { Log.i("VM/getBlocks", Gson().toJson(blocks)) } catch (e: Exception) { Log.i("VM/getBlocks", blocks.toString()) }
                    // Filter for today like Frontend does
                    val todayBlocks = filterBlocksForToday(blocks)
                    val entries = todayBlocks
                        .mapNotNull { b ->
                            try {
                                val start = b.startAt?.let { OffsetDateTime.parse(it) }
                                val label = b.goal ?: b.title
                                if (start != null) {
                                    val time = start.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
                                    TimelineEntry(time = time, label = label)
                                } else null
                            } catch (e: Exception) { null }
                        }
                        .distinctBy { it.time }
                        .sortedBy { it.time }
                    _dayTimeline.value = entries
                }
                .catch { e -> _error.value = e.message }
                .launchIn(viewModelScope)
            
            // Load reflections
            reflectionsRepository.getReflections()
                .onEach { reflections ->
                    // Filter for today like Frontend does
                    val todayReflections = filterReflectionsForToday(reflections)
                    _todayReflections.value = todayReflections
                    try { Log.i("VM/getReflections", Gson().toJson(todayReflections)) } catch (e: Exception) { Log.i("VM/getReflections", todayReflections.toString()) }
                }
                .catch { e -> _error.value = e.message }
                .launchIn(viewModelScope)
            
            // Load day summary
            reflectionsRepository.getDaySummary()
                .onEach { summary ->
                    _dayReview.value = summary
                    try { Log.i("VM/getDaySummary", Gson().toJson(summary)) } catch (e: Exception) { Log.i("VM/getDaySummary", summary.toString()) }
                }
                .catch { e -> _error.value = e.message }
                .launchIn(viewModelScope)
            
            _isLoading.value = false
            isLoadingData = false
        } catch (e: Exception) {
            _error.value = e.message
            _isLoading.value = false
            isLoadingData = false
        }
    }
    
    fun toggleGoal(goal: DayGoal) {
        viewModelScope.launch {
            try {
                val updated = goal.copy(completed = !goal.completed)
                goalsRepository.updateGoal(goal.id, updated)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }
    
    fun openAddGoalModal() {
        _showAddGoalModal.value = true
        _newGoalTitle.value = ""
    }
    
    fun closeAddGoalModal() {
        _showAddGoalModal.value = false
    }
    
    fun updateNewGoalTitle(title: String) {
        _newGoalTitle.value = title
    }
    
    fun addGoal() {
        if (_newGoalTitle.value.isBlank()) return
        
        viewModelScope.launch {
            try {
                val newGoal = DayGoal(
                    id = "", // Backend generiert die ID
                    title = _newGoalTitle.value
                )
                goalsRepository.createGoal(newGoal)
                closeAddGoalModal()
                loadTodayData()
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }
    
    @Suppress("NewApi")
    fun submitReflection() {
        viewModelScope.launch {
            try {
                val reflection = Reflection(
                    id = "",
                    score = _reflectionScore.value,
                    note = _reflectionNote.value,
                    createdAt = java.time.OffsetDateTime.now().toString()
                )
                reflectionsRepository.createReflection(reflection)
                closeReflectionForm()
                loadTodayData()
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }
    
    fun openReflectionForm() {
        _showReflectionForm.value = true
        _reflectionScore.value = 5
        _reflectionNote.value = ""
    }
    
    fun closeReflectionForm() {
        _showReflectionForm.value = false
    }
    
    fun updateReflectionScore(score: Int) {
        _reflectionScore.value = score
    }
    
    fun updateReflectionNote(note: String) {
        _reflectionNote.value = note
    }
    
    fun clearError() {
        _error.value = null
    }
    
    // Helper function to filter focus blocks for today (like Frontend does)
    private fun filterBlocksForToday(allBlocks: List<FocusBlock>): List<FocusBlock> {
        return allBlocks.filter { block ->
            if (block.startAt == null) return@filter false
            try {
                val blockDate = OffsetDateTime.parse(block.startAt).toLocalDate()
                val now = LocalDate.now()
                blockDate == now
            } catch (e: Exception) {
                false
            }
        }
    }
    
    // Helper function to filter reflections for today (like Frontend does)
    private fun filterReflectionsForToday(allReflections: List<Reflection>): List<Reflection> {
        return allReflections.filter { ref ->
            if (ref.createdAt.isEmpty()) return@filter false
            try {
                if (ref.createdAt.startsWith(todayDate)) {
                    return@filter true
                }
                val refDateTime = OffsetDateTime.parse(ref.createdAt)
                val refDate = String.format("%04d-%02d-%02d", 
                    refDateTime.year, refDateTime.monthValue, refDateTime.dayOfMonth)
                refDate == todayDate
            } catch (e: Exception) {
                false
            }
        }
    }
    
    fun startFocusBlock() {
        viewModelScope.launch {
            try {
                val block = _currentFocusBlock.value
                if (block != null) {
                    focusRepository.startFocusBlock(block.id)
                    // Only reload the current focus block instead of all data
                    focusRepository.getCurrentFocusBlock()
                        .onEach { updatedBlock -> _currentFocusBlock.value = updatedBlock }
                        .catch { e -> _error.value = e.message }
                        .launchIn(viewModelScope)
                }
            } catch (e: Exception) {
                _error.value = "Fehler beim Starten: ${e.message}"
            }
        }
    }
    
    fun finishFocusBlock() {
        viewModelScope.launch {
            try {
                val block = _currentFocusBlock.value
                if (block != null) {
                    focusRepository.finishFocusBlock(block.id)
                    // Only reload the current focus block instead of all data
                    focusRepository.getCurrentFocusBlock()
                        .onEach { updatedBlock -> _currentFocusBlock.value = updatedBlock }
                        .catch { e -> _error.value = e.message }
                        .launchIn(viewModelScope)
                }
            } catch (e: Exception) {
                _error.value = "Fehler beim Beenden: ${e.message}"
            }
        }
    }
}
