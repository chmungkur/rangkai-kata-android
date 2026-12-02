package com.contoh.kumpulanpantun

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.contoh.kumpulanpantun.ads.AdBannerHelper
import com.contoh.kumpulanpantun.databinding.ActivityMainBinding
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.ui.AboutFragment
import com.contoh.kumpulanpantun.ui.FavoriteFragment
import com.contoh.kumpulanpantun.ui.HomeFragment
import com.contoh.kumpulanpantun.ui.MyQuotesFragment
import com.contoh.kumpulanpantun.ui.TampilFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adBannerHelper: AdBannerHelper

    private lateinit var homeFragment: HomeFragment
    private lateinit var favoriteFragment: FavoriteFragment
    private lateinit var tampilFragment: TampilFragment
    private lateinit var myQuotesFragment: MyQuotesFragment
    private lateinit var aboutFragment: AboutFragment
    private var activeFragment: Fragment? = null

    private lateinit var backPressedCallback: OnBackPressedCallback

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()
        syncSystemBarAppearance()
        setupFragments(savedInstanceState)

        if (activeFragment === tampilFragment) {
            tampilFragment.onPageSelected()
        }

        setupBottomNavigation()
        setupBackNavigation()

        if (savedInstanceState == null) {
            handleDeepLinkIntent(intent)
        }

        adBannerHelper = AdBannerHelper(this, binding.adBannerContainer)
        adBannerHelper.initializeAndLoadBanner(
            onPrivacyStatusUpdated = {
                if (::aboutFragment.isInitialized && aboutFragment.isAdded) {
                    aboutFragment.refreshAdPrivacyButton()
                }
            },
            onAdsReady = {
                if (::tampilFragment.isInitialized) {
                    tampilFragment.onAdsSdkReady()
                }
            }
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun setupBackNavigation() {
        backPressedCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (activeFragment !== homeFragment) {
                    binding.bottomNavigation.selectedItemId = R.id.nav_home
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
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

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom)
            WindowInsetsCompat.CONSUMED
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNavigation) { view, _ ->
            view.setPadding(view.paddingLeft, 0, view.paddingRight, 0)
            WindowInsetsCompat.CONSUMED
        }
        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun syncSystemBarAppearance() {
        val isNightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isNightMode
        controller.isAppearanceLightNavigationBars = !isNightMode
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
        adBannerHelper.destroy()
        super.onDestroy()
    }

    fun isAdPrivacyOptionsRequired(): Boolean {
        return ::adBannerHelper.isInitialized && adBannerHelper.isPrivacyOptionsRequired()
    }

    fun showAdPrivacyOptionsForm() {
        if (::adBannerHelper.isInitialized) {
            adBannerHelper.showPrivacyOptionsForm {
                if (::aboutFragment.isInitialized && aboutFragment.isAdded) {
                    aboutFragment.refreshAdPrivacyButton()
                }
            }
        }
    }

    private fun setupFragments(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) {
            homeFragment = HomeFragment()
            favoriteFragment = FavoriteFragment()
            tampilFragment = TampilFragment()
            myQuotesFragment = MyQuotesFragment()
            aboutFragment = AboutFragment()

            supportFragmentManager.beginTransaction()
                .add(R.id.fragmentContainer, aboutFragment, TAG_ABOUT)
                .hide(aboutFragment)
                .add(R.id.fragmentContainer, myQuotesFragment, TAG_MY_QUOTES)
                .hide(myQuotesFragment)
                .add(R.id.fragmentContainer, tampilFragment, TAG_TAMPIL)
                .hide(tampilFragment)
                .add(R.id.fragmentContainer, favoriteFragment, TAG_FAVORITE)
                .hide(favoriteFragment)
                .add(R.id.fragmentContainer, homeFragment, TAG_HOME)
                .commit()

            activeFragment = homeFragment
        } else {
            homeFragment = supportFragmentManager.findFragmentByTag(TAG_HOME) as? HomeFragment
                ?: HomeFragment()
            tampilFragment = supportFragmentManager.findFragmentByTag(TAG_TAMPIL) as? TampilFragment
                ?: TampilFragment()
            favoriteFragment = supportFragmentManager.findFragmentByTag(TAG_FAVORITE) as? FavoriteFragment
                ?: FavoriteFragment()
            myQuotesFragment = supportFragmentManager.findFragmentByTag(TAG_MY_QUOTES) as? MyQuotesFragment
                ?: MyQuotesFragment()
            aboutFragment = supportFragmentManager.findFragmentByTag(TAG_ABOUT) as? AboutFragment
                ?: AboutFragment()

            val activeTag = savedInstanceState.getString(KEY_ACTIVE_TAG, TAG_HOME)
            activeFragment = when (activeTag) {
                TAG_TAMPIL -> tampilFragment
                TAG_FAVORITE -> favoriteFragment
                TAG_MY_QUOTES -> myQuotesFragment
                TAG_ABOUT -> aboutFragment
                else -> homeFragment
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val activeTag = when (activeFragment) {
            tampilFragment -> TAG_TAMPIL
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
                    homeFragment.refreshFavoriteIcon()
                    true
                }
                R.id.nav_tampil -> {
                    switchFragment(tampilFragment)
                    tampilFragment.refreshTampil()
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

        if (current === tampilFragment) {
            tampilFragment.onPageUnselected()
        }

        if (target === tampilFragment) {
            tampilFragment.onPageSelected()
        }

        val transaction = supportFragmentManager.beginTransaction()
        if (current != null) {
            transaction.hide(current)
        }
        transaction.show(target).commit()
        activeFragment = target
    }

    companion object {
        const val EXTRA_QUOTE_CATEGORY = "extra_quote_category"
        const val EXTRA_QUOTE_ID = "extra_quote_id"

        private const val TAG_HOME = "tag_home"
        private const val TAG_FAVORITE = "tag_favorite"
        private const val TAG_TAMPIL = "tag_tampil"
        private const val TAG_MY_QUOTES = "tag_my_quotes"
        private const val TAG_ABOUT = "tag_about"
        private const val KEY_ACTIVE_TAG = "key_active_tag"
    }
}
