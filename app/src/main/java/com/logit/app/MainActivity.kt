package com.logit.app

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.logit.app.databinding.ActivityMainBinding
import com.logit.app.ui.explore.ExploreFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private lateinit var exploreFragment: ExploreFragment
    private lateinit var logFragment: LogFragment
    private lateinit var feedFragment: FeedFragment
    private lateinit var profileFragment: ProfileFragment

    private var currentTabId = R.id.tabExplore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
            selectTab(R.id.tabExplore)
        } else {
            currentTabId = savedInstanceState.getInt(KEY_SELECTED_TAB, R.id.tabExplore)
            selectTab(currentTabId)
        }

        binding.tabExplore.setOnClickListener { selectTab(R.id.tabExplore) }
        binding.tabLog.setOnClickListener { selectTab(R.id.tabLog) }
        binding.tabFeed.setOnClickListener { selectTab(R.id.tabFeed) }
        binding.tabProfile.setOnClickListener { selectTab(R.id.tabProfile) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_SELECTED_TAB, currentTabId)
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

    private fun selectTab(tabId: Int) {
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

    companion object {
        private const val KEY_SELECTED_TAB = "KEY_SELECTED_TAB"
        private const val TAG_EXPLORE = "EXPLORE"
        private const val TAG_LOG = "LOG"
        private const val TAG_FEED = "FEED"
        private const val TAG_PROFILE = "PROFILE"
    }
}
