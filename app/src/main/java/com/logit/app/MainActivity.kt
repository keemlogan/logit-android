package com.logit.app

import android.Manifest
import android.animation.ObjectAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.libraries.places.api.Places
import com.google.firebase.auth.FirebaseAuth
import com.logit.app.data.SavedLogs
import com.logit.app.data.firestore.FirestoreUsers
import com.logit.app.data.sample.SampleUsers
import com.logit.app.databinding.ActivityMainBinding
import com.logit.app.log.HistoryService
import com.logit.app.log.LocationHistoryPreferences
import com.logit.app.log.LocationService
import com.logit.app.log.LogSession
import com.logit.app.ui.explore.ExploreFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private lateinit var exploreFragment: ExploreFragment
    private lateinit var logFragment: LogFragment
    private lateinit var feedFragment: FeedFragment
    private lateinit var profileFragment: ProfileFragment

    private var currentTabId = R.id.tabExplore

    private var liveAnim: ObjectAnimator? = null
    private var liveTimerJob: Job? = null

    private var pendingAddSpotLat: Double? = null
    private var pendingAddSpotLng: Double? = null
    private var isRestoring = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Places.isInitialized()) {
            Places.initializeWithNewPlacesApiEnabled(applicationContext, BuildConfig.MAPS_API_KEY)
        }
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null) {
            startActivity(Intent(this, SignInActivity::class.java))
            finish()
            return
        }
        SampleUsers.updateMe(currentUser.uid, currentUser.email)
        lifecycleScope.launch {
            try {
                val existing = FirestoreUsers.get(currentUser.uid)
                if (existing == null) {
                    FirestoreUsers.save(SampleUsers.ME)
                } else {
                    SampleUsers.ME = SampleUsers.ME.copy(bio = existing.bio)
                }
            } catch (_: Exception) {}
            try {
                SavedLogs.load(currentUser.uid)
            } catch (_: Exception) {}
        }

        LogSession.init(this)
        val hasLocationPermission = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (LocationHistoryPreferences.isEnabled(this)) {
            if (hasLocationPermission) {
                HistoryService.start(this)
            } else {
                LocationHistoryPreferences.setEnabled(this, false)
            }
        }
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()

        exploreFragment = supportFragmentManager.findFragmentByTag(TAG_EXPLORE) as? ExploreFragment ?: ExploreFragment()
        logFragment = supportFragmentManager.findFragmentByTag(TAG_LOG) as? LogFragment ?: LogFragment()
        feedFragment = supportFragmentManager.findFragmentByTag(TAG_FEED) as? FeedFragment ?: FeedFragment()
        profileFragment = supportFragmentManager.findFragmentByTag(TAG_PROFILE) as? ProfileFragment ?: ProfileFragment()

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .add(R.id.fragmentContainer, exploreFragment, TAG_EXPLORE)
                .add(R.id.fragmentContainer, logFragment, TAG_LOG)
                .add(R.id.fragmentContainer, feedFragment, TAG_FEED)
                .add(R.id.fragmentContainer, profileFragment, TAG_PROFILE)
                .hide(logFragment)
                .hide(feedFragment)
                .hide(profileFragment)
                .show(exploreFragment)
                .commit()

            val openLogTab = intent?.getBooleanExtra("open_log_tab", false) == true
            if (openLogTab) {
                intent?.removeExtra("open_log_tab")
                selectTab(R.id.tabLog)
            }

            if (!LogSession.isRecording) {
                isRestoring = true
                handleIntent(intent)
                lifecycleScope.launch(Dispatchers.IO) {
                    val restored = LogSession.restoreIfNeeded(applicationContext)
                    withContext(Dispatchers.Main) {
                        isRestoring = false
                        if (restored) {
                            val hasPermission = ContextCompat.checkSelfPermission(
                                this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                                this@MainActivity, Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPermission) {
                                LocationService.start(applicationContext)
                            }
                        }
                        if (pendingAddSpotLat != null && pendingAddSpotLng != null) {
                            consumePendingAddSpot()
                        } else if (openLogTab) {
                            selectTab(R.id.tabLog)
                        } else {
                            if (restored) {
                                selectTab(R.id.tabLog)
                            } else if (LogSession.finished != null) {
                                selectTab(R.id.tabLog)
                                push(PublishFragment())
                            } else {
                                selectTab(R.id.tabExplore)
                            }
                        }
                    }
                }
            } else {
                handleIntent(intent)
                if (!openLogTab) {
                    selectTab(R.id.tabLog)
                }
                consumePendingAddSpot()
            }
        } else {
            currentTabId = savedInstanceState.getInt(KEY_SELECTED_TAB, R.id.tabExplore)
            binding.tabExplore.isSelected = (currentTabId == R.id.tabExplore)
            binding.tabLog.isSelected = (currentTabId == R.id.tabLog)
            binding.tabFeed.isSelected = (currentTabId == R.id.tabFeed)
            binding.tabProfile.isSelected = (currentTabId == R.id.tabProfile)
        }

        binding.tabExplore.setOnClickListener { selectTab(R.id.tabExplore, confirmLeave = true) }
        binding.tabLog.setOnClickListener { selectTab(R.id.tabLog, confirmLeave = true) }
        binding.tabFeed.setOnClickListener { selectTab(R.id.tabFeed, confirmLeave = true) }
        binding.tabProfile.setOnClickListener { selectTab(R.id.tabProfile, confirmLeave = true) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                LogSession.recording.collect { recording ->
                    if (recording != null) {
                        binding.logButtonIcon.visibility = View.GONE
                        binding.logButtonLive.visibility = View.VISIBLE
                        val px9 = (9 * resources.displayMetrics.density).toInt()
                        binding.logButton.setPadding(px9, binding.logButton.paddingTop, px9, binding.logButton.paddingBottom)
                        binding.logButton.updateLayoutParams {
                            width = ViewGroup.LayoutParams.WRAP_CONTENT
                        }
                        startLiveAnimation()
                        startLiveTimer(recording.startedAt)
                    } else {
                        stopLiveTimer()
                        stopLiveAnimation()
                        binding.logButtonLive.visibility = View.GONE
                        binding.logButtonIcon.visibility = View.VISIBLE
                        binding.logButton.setPadding(0, binding.logButton.paddingTop, 0, binding.logButton.paddingBottom)
                        binding.logButton.updateLayoutParams {
                            width = (46 * resources.displayMetrics.density).toInt()
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("open_add_spot", false) == true) {
            val lat = intent.getDoubleExtra("lat", 0.0)
            val lng = intent.getDoubleExtra("lng", 0.0)
            intent.removeExtra("open_add_spot")
            pendingAddSpotLat = lat
            pendingAddSpotLng = lng
            if (!isRestoring) {
                consumePendingAddSpot()
            }
        }
        if (intent?.getBooleanExtra("open_log_tab", false) == true) {
            intent.removeExtra("open_log_tab")
            selectTab(R.id.tabLog)
        }
    }

    private fun consumePendingAddSpot() {
        val lat = pendingAddSpotLat ?: return
        val lng = pendingAddSpotLng ?: return
        pendingAddSpotLat = null
        pendingAddSpotLng = null
        selectTab(R.id.tabLog)
        if (LogSession.isRecording) {
            AddSpotSheet.newInstance(lat, lng).show(supportFragmentManager, "AddSpotSheet")
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_SELECTED_TAB, currentTabId)
    }

    private fun startLiveAnimation() {
        if (liveAnim == null) {
            liveAnim = ObjectAnimator.ofFloat(binding.liveDot, View.ALPHA, 1f, 0.3f, 1f).apply {
                duration = 1100L
                repeatCount = ObjectAnimator.INFINITE
            }
        }
        if (liveAnim?.isRunning == false) {
            liveAnim?.start()
        }
    }

    private fun stopLiveAnimation() {
        liveAnim?.cancel()
        binding.liveDot.alpha = 1f
    }

    private fun startLiveTimer(startedAt: Long) {
        liveTimerJob?.cancel()
        liveTimerJob = lifecycleScope.launch {
            while (true) {
                val elapsedMillis = System.currentTimeMillis() - startedAt
                binding.liveTime.text = formatHm(elapsedMillis)
                delay(1000L)
            }
        }
    }

    private fun stopLiveTimer() {
        liveTimerJob?.cancel()
        liveTimerJob = null
    }

    private fun formatHm(millis: Long): String {
        val totalMinutes = (millis / 60000).coerceAtLeast(0)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return String.format(Locale.US, "%d:%02d", hours, minutes)
    }

    private fun applySystemBarInsets() {
        // Apply system bar insets to prevent UI elements from being obscured by status bar and navigation gesture bar
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.fragmentContainer.setPadding(
                binding.fragmentContainer.paddingLeft,
                systemBars.top,
                binding.fragmentContainer.paddingRight,
                binding.fragmentContainer.paddingBottom,
            )
            binding.bottomNav.setPadding(
                binding.bottomNav.paddingLeft,
                binding.bottomNav.paddingTop,
                binding.bottomNav.paddingRight,
                systemBars.bottom,
            )
            insets
        }
    }

    internal fun push(fragment: Fragment) {
        val topFragment = supportFragmentManager.fragments.lastOrNull { it.isAdded && !it.isHidden }
        if (topFragment != null && topFragment::class == fragment::class) {
            if (areBundlesEqual(topFragment.arguments, fragment.arguments)) {
                return
            }
        }
        val fragmentToHide = topFragment ?: when (currentTabId) {
            R.id.tabExplore -> exploreFragment
            R.id.tabLog -> logFragment
            R.id.tabFeed -> feedFragment
            R.id.tabProfile -> profileFragment
            else -> exploreFragment
        }
        supportFragmentManager.beginTransaction()
            .hide(fragmentToHide)
            .add(R.id.fragmentContainer, fragment)
            .addToBackStack(null)
            .commit()
    }

    @Suppress("DEPRECATION")
    private fun areBundlesEqual(b1: Bundle?, b2: Bundle?): Boolean {
        if (b1 == null && b2 == null) return true
        if (b1 == null || b2 == null) {
            val nonNull = b1 ?: b2
            return nonNull?.isEmpty == true
        }
        if (b1.size() != b2.size()) return false
        for (key in b1.keySet()) {
            if (!b2.containsKey(key)) return false
            if (b1.get(key) != b2.get(key)) return false
        }
        return true
    }

    internal fun selectTab(tabId: Int, confirmLeave: Boolean = false) {
        val topFragment = supportFragmentManager.fragments.lastOrNull { it.isAdded && !it.isHidden }
        if (confirmLeave && topFragment is PublishFragment) {
            com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setMessage(R.string.publish_dialog_leave_message)
                .setNegativeButton(R.string.publish_dialog_stay) { dialog, _ ->
                    dialog.dismiss()
                }
                .setPositiveButton(R.string.publish_dialog_leave) { dialog, _ ->
                    dialog.dismiss()
                    switchTab(tabId)
                }
                .show()
            return
        }
        switchTab(tabId)
    }

    private fun switchTab(tabId: Int) {
        val previousTabId = currentTabId
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        currentTabId = tabId
        binding.tabExplore.isSelected = (tabId == R.id.tabExplore)
        binding.tabLog.isSelected = (tabId == R.id.tabLog)
        binding.tabFeed.isSelected = (tabId == R.id.tabFeed)
        binding.tabProfile.isSelected = (tabId == R.id.tabProfile)

        val transaction = supportFragmentManager.beginTransaction()
        when (tabId) {
            R.id.tabExplore -> {
                transaction.show(exploreFragment)
                    .hide(logFragment)
                    .hide(feedFragment)
                    .hide(profileFragment)
                if (previousTabId != R.id.tabExplore) {
                    exploreFragment.reshuffle()
                }
            }
            R.id.tabLog -> {
                transaction.hide(exploreFragment)
                    .show(logFragment)
                    .hide(feedFragment)
                    .hide(profileFragment)
            }
            R.id.tabFeed -> {
                transaction.hide(exploreFragment)
                    .hide(logFragment)
                    .show(feedFragment)
                    .hide(profileFragment)
            }
            R.id.tabProfile -> {
                transaction.hide(exploreFragment)
                    .hide(logFragment)
                    .hide(feedFragment)
                    .show(profileFragment)
            }
        }
        transaction.commit()
    }

    internal fun reloadFeed() {
        feedFragment.scrollToTopOnNextLoad = true
        feedFragment.loadLogs()
    }

    internal fun reloadExplore() {
        exploreFragment.loadLogs()
    }

    companion object {
        private const val KEY_SELECTED_TAB = "KEY_SELECTED_TAB"
        private const val TAG_EXPLORE = "EXPLORE"
        private const val TAG_LOG = "LOG"
        private const val TAG_FEED = "FEED"
        private const val TAG_PROFILE = "PROFILE"
    }
}
