package com.logit.app

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.logit.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private lateinit var exploreFragment: ExploreFragment
    private lateinit var logFragment: LogFragment
    private lateinit var feedFragment: FeedFragment
    private lateinit var profileFragment: ProfileFragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }

        exploreFragment = supportFragmentManager.findFragmentByTag(TAG_EXPLORE) as? ExploreFragment ?: ExploreFragment()
        logFragment = supportFragmentManager.findFragmentByTag(TAG_LOG) as? LogFragment ?: LogFragment()
        feedFragment = supportFragmentManager.findFragmentByTag(TAG_FEED) as? FeedFragment ?: FeedFragment()
        profileFragment = supportFragmentManager.findFragmentByTag(TAG_PROFILE) as? ProfileFragment ?: ProfileFragment()

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .add(R.id.navHostFragment, exploreFragment, TAG_EXPLORE)
                .add(R.id.navHostFragment, logFragment, TAG_LOG)
                .add(R.id.navHostFragment, feedFragment, TAG_FEED)
                .add(R.id.navHostFragment, profileFragment, TAG_PROFILE)
                .hide(logFragment)
                .hide(feedFragment)
                .hide(profileFragment)
                .show(exploreFragment)
                .commit()
        } else {
            showFragmentFor(binding.bottomNavigationView.selectedItemId)
        }

        binding.bottomNavigationView.setOnItemSelectedListener { item ->
            showFragmentFor(item.itemId)
            true
        }

        binding.bottomNavigationView.setOnItemReselectedListener {
            // Do nothing on reselection to maintain state
        }
    }

    private fun showFragmentFor(itemId: Int) {
        val transaction = supportFragmentManager.beginTransaction()
        when (itemId) {
            R.id.nav_explore -> {
                transaction.show(exploreFragment)
                    .hide(logFragment)
                    .hide(feedFragment)
                    .hide(profileFragment)
            }
            R.id.nav_log -> {
                transaction.hide(exploreFragment)
                    .show(logFragment)
                    .hide(feedFragment)
                    .hide(profileFragment)
            }
            R.id.nav_feed -> {
                transaction.hide(exploreFragment)
                    .hide(logFragment)
                    .show(feedFragment)
                    .hide(profileFragment)
            }
            R.id.nav_profile -> {
                transaction.hide(exploreFragment)
                    .hide(logFragment)
                    .hide(feedFragment)
                    .show(profileFragment)
            }
        }
        transaction.commit()
    }

    companion object {
        private const val TAG_EXPLORE = "EXPLORE"
        private const val TAG_LOG = "LOG"
        private const val TAG_FEED = "FEED"
        private const val TAG_PROFILE = "PROFILE"
    }
}
