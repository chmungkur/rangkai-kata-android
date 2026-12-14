package com.contoh.kumpulanpantun

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.ViewGroupCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.contoh.kumpulanpantun.ads.AdBannerHelper
import com.contoh.kumpulanpantun.databinding.ActivityMainBinding
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.ui.AboutFragment
import com.contoh.kumpulanpantun.ui.FavoriteFragment
import com.contoh.kumpulanpantun.ui.HomeFragment
import com.contoh.kumpulanpantun.ui.MyQuotesFragment
import com.contoh.kumpulanpantun.utils.EdgeToEdgeHelper

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adBannerHelper: AdBannerHelper

    private lateinit var homeFragment: HomeFragment
    private lateinit var favoriteFragment: FavoriteFragment
    private lateinit var myQuotesFragment: MyQuotesFragment
    private lateinit var aboutFragment: AboutFragment
    private var activeFragment: Fragment? = null
    @Volatile
    private var isAdsSdkReady: Boolean = false

    private lateinit var backPressedCallback: OnBackPressedCallback
    private var pendingStoragePermissionCallback: ((Boolean) -> Unit)? = null

    private val legacyStoragePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        val callback = pendingStoragePermissionCallback
        pendingStoragePermissionCallback = null
        callback?.invoke(isGranted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()
        syncSystemBarAppearance()
        setupFragments(savedInstanceState)

        setupBottomNavigation()
        setupBackNavigation()

        if (savedInstanceState == null) {
            handleDeepLinkIntent(intent)
        }

        adBannerHelper = AdBannerHelper(
            activity = this,
            container = binding.adBannerContainer,
            onBannerVisibilityChanged = { visible ->
                binding.adBannerDivider.visibility = if (visible) View.VISIBLE else View.GONE
                ViewCompat.requestApplyInsets(binding.root)
            }
        )
        adBannerHelper.initializeAndLoadBanner(
            onPrivacyStatusUpdated = {
                if (!isFinishing && !isDestroyed && ::aboutFragment.isInitialized && aboutFragment.isAdded) {
                    aboutFragment.refreshAdPrivacyButton()
                }
            },
            onAdsReady = {
                isAdsSdkReady = true
                if (!isFinishing && !isDestroyed && ::homeFragment.isInitialized && homeFragment.isAdded) {
                    homeFragment.onAdsSdkReady()
                }
            }
        )
    }

    fun isAdsSdkReady(): Boolean = isAdsSdkReady

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    fun requestLegacyStoragePermission(onResult: (Boolean) -> Unit) {
        pendingStoragePermissionCallback = onResult
        legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

    private fun setupBackNavigation() {
        backPressedCallback = object : OnBackPressedCallback(activeFragment !== homeFragment) {
            override fun handleOnBackPressed() {
                binding.bottomNavigation.selectedItemId = R.id.nav_home
            }
        }
        onBackPressedDispatcher.addCallback(this, backPressedCallback)
    }

    private fun handleDeepLinkIntent(targetIntent: Intent?) {
        val categoryName = targetIntent?.getStringExtra(EXTRA_QUOTE_CATEGORY) ?: return
        val quoteId = targetIntent.getIntExtra(EXTRA_QUOTE_ID, -1)
        if (quoteId <= 0) return

        val category = CategoryType.fromName(categoryName)
        targetIntent.removeExtra(EXTRA_QUOTE_CATEGORY)
        targetIntent.removeExtra(EXTRA_QUOTE_ID)

        openQuoteInHome(category, quoteId)
    }

    fun openQuoteInHome(category: CategoryType, quoteId: Int) {
        if (quoteId <= 0 || !::homeFragment.isInitialized) return
        binding.bottomNavigation.selectedItemId = R.id.nav_home
        switchFragment(homeFragment)
        homeFragment.openSpecificQuote(category, quoteId)
    }

    fun openCustomQuoteInHome(category: CategoryType, customText: String) {
        if (customText.isBlank() || !::homeFragment.isInitialized) return
        binding.bottomNavigation.selectedItemId = R.id.nav_home
        switchFragment(homeFragment)
        homeFragment.openCustomQuote(category, customText)
    }

    fun onBackupRestored() {
        if (::homeFragment.isInitialized) {
            homeFragment.syncAfterPreferencesRestore()
        }
        if (::favoriteFragment.isInitialized) {
            favoriteFragment.refreshFavorites()
        }
        if (::myQuotesFragment.isInitialized) {
            myQuotesFragment.refreshQuotes()
        }
    }

    private fun applySystemBarInsets() {
        ViewGroupCompat.installCompatInsetsDispatch(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val barsAndCutout = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val imeInsets = windowInsets.getInsets(WindowInsetsCompat.Type.ime())
            val isBannerVisible = binding.adBannerContainer.visibility == View.VISIBLE
            val bottomChromeHeight = binding.bottomNavigation.height +
                (if (binding.adBannerDivider.visibility == View.VISIBLE) binding.adBannerDivider.height else 0) +
                (if (isBannerVisible) binding.adBannerContainer.height else 0)

            val fragmentImeBottom = EdgeToEdgeHelper.computeFragmentImeBottomPadding(
                imeBottomInset = imeInsets.bottom,
                bottomChromeHeight = bottomChromeHeight
            )
            binding.fragmentContainer.setPadding(
                barsAndCutout.left,
                barsAndCutout.top,
                barsAndCutout.right,
                fragmentImeBottom
            )

            binding.bottomNavigation.setPadding(
                barsAndCutout.left,
                0,
                barsAndCutout.right,
                if (isBannerVisible) 0 else barsAndCutout.bottom
            )

            binding.adBannerContainer.setPadding(
                barsAndCutout.left,
                0,
                barsAndCutout.right,
                if (isBannerVisible) barsAndCutout.bottom else 0
            )

            WindowInsetsCompat.CONSUMED
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNavigation) { _, _ ->
            WindowInsetsCompat.CONSUMED
        }

        binding.bottomNavigation.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if ((bottom - top) != (oldBottom - oldTop)) {
                ViewCompat.requestApplyInsets(binding.root)
            }
        }
        binding.adBannerContainer.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if ((bottom - top) != (oldBottom - oldTop)) {
                ViewCompat.requestApplyInsets(binding.root)
            }
        }

        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun syncSystemBarAppearance() {
        EdgeToEdgeHelper.syncSystemBarAppearance(window, resources)
    }

    override fun onResume() {
        super.onResume()
        adBannerHelper.resume()
    }

    override fun onPause() {
        adBannerHelper.pause()
        super.onPause()
    }

    override fun onDestroy() {
        pendingStoragePermissionCallback = null
        adBannerHelper.destroy()
        super.onDestroy()
    }

    fun isAdPrivacyOptionsRequired(): Boolean {
        return ::adBannerHelper.isInitialized && adBannerHelper.isPrivacyOptionsRequired()
    }

    fun showAdPrivacyOptionsForm() {
        if (::adBannerHelper.isInitialized && !isFinishing && !isDestroyed) {
            adBannerHelper.showPrivacyOptionsForm {
                if (!isFinishing && !isDestroyed && ::aboutFragment.isInitialized && aboutFragment.isAdded) {
                    aboutFragment.refreshAdPrivacyButton()
                }
            }
        }
    }

    private fun setupFragments(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) {
            homeFragment = HomeFragment()
            favoriteFragment = FavoriteFragment()
            myQuotesFragment = MyQuotesFragment()
            aboutFragment = AboutFragment()

            supportFragmentManager.beginTransaction()
                .add(R.id.fragmentContainer, aboutFragment, TAG_ABOUT)
                .hide(aboutFragment)
                .add(R.id.fragmentContainer, myQuotesFragment, TAG_MY_QUOTES)
                .hide(myQuotesFragment)
                .add(R.id.fragmentContainer, favoriteFragment, TAG_FAVORITE)
                .hide(favoriteFragment)
                .add(R.id.fragmentContainer, homeFragment, TAG_HOME)
                .commitNow()

            activeFragment = homeFragment
            binding.bottomNavigation.selectedItemId = R.id.nav_home
        } else {
            homeFragment = supportFragmentManager.findFragmentByTag(TAG_HOME) as? HomeFragment
                ?: HomeFragment()
            favoriteFragment = supportFragmentManager.findFragmentByTag(TAG_FAVORITE) as? FavoriteFragment
                ?: FavoriteFragment()
            myQuotesFragment = supportFragmentManager.findFragmentByTag(TAG_MY_QUOTES) as? MyQuotesFragment
                ?: MyQuotesFragment()
            aboutFragment = supportFragmentManager.findFragmentByTag(TAG_ABOUT) as? AboutFragment
                ?: AboutFragment()

            val activeTag = savedInstanceState.getString(KEY_ACTIVE_TAG, TAG_HOME)
            val resolvedActive = when (activeTag) {
                TAG_FAVORITE -> favoriteFragment
                TAG_MY_QUOTES -> myQuotesFragment
                TAG_ABOUT -> aboutFragment
                else -> homeFragment
            }

            val tx = supportFragmentManager.beginTransaction()
            val allFragments = listOf(
                TAG_HOME to homeFragment,
                TAG_FAVORITE to favoriteFragment,
                TAG_MY_QUOTES to myQuotesFragment,
                TAG_ABOUT to aboutFragment
            )
            allFragments.forEach { (tag, fragment) ->
                if (!fragment.isAdded) {
                    tx.add(R.id.fragmentContainer, fragment, tag)
                }
                if (fragment === resolvedActive) {
                    tx.show(fragment)
                } else {
                    tx.hide(fragment)
                }
            }
            tx.commitNow()

            activeFragment = resolvedActive
            binding.bottomNavigation.selectedItemId = when (resolvedActive) {
                favoriteFragment -> R.id.nav_favorite
                myQuotesFragment -> R.id.nav_my_quotes
                aboutFragment -> R.id.nav_about
                else -> R.id.nav_home
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val activeTag = when (activeFragment) {
            favoriteFragment -> TAG_FAVORITE
            myQuotesFragment -> TAG_MY_QUOTES
            aboutFragment -> TAG_ABOUT
            else -> TAG_HOME
        }
        outState.putString(KEY_ACTIVE_TAG, activeTag)
    }

    private fun setupBottomNavigation() {
        binding.bottomNavigation.setOnItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_home -> {
                    switchFragment(homeFragment)
                    homeFragment.syncAppearanceAndFavorites()
                    true
                }
                R.id.nav_favorite -> {
                    switchFragment(favoriteFragment)
                    favoriteFragment.refreshFavorites()
                    true
                }
                R.id.nav_my_quotes -> {
                    switchFragment(myQuotesFragment)
                    myQuotesFragment.refreshQuotes()
                    true
                }
                R.id.nav_about -> {
                    switchFragment(aboutFragment)
                    aboutFragment.refreshAdPrivacyButton()
                    true
                }
                else -> false
            }
        }
    }

    private fun switchFragment(target: Fragment) {
        val current = activeFragment
        if (current === target) return

        val transaction = supportFragmentManager.beginTransaction()
        if (current != null) {
            transaction.hide(current)
        }
        transaction.show(target).commit()
        activeFragment = target
        if (::backPressedCallback.isInitialized) {
            backPressedCallback.isEnabled = target !== homeFragment
        }
    }

    companion object {
        const val EXTRA_QUOTE_CATEGORY = "extra_quote_category"
        const val EXTRA_QUOTE_ID = "extra_quote_id"

        private const val TAG_HOME = "tag_home"
        private const val TAG_FAVORITE = "tag_favorite"
        private const val TAG_MY_QUOTES = "tag_my_quotes"
        private const val TAG_ABOUT = "tag_about"
        private const val KEY_ACTIVE_TAG = "key_active_tag"
    }
}
