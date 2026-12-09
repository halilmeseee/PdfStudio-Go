package com.halil.pdfstudiogo.util

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import com.halil.pdfstudiogo.model.AppLanguage
import java.util.Locale

object LocaleHelper {

    fun resolveLocale(language: AppLanguage): Locale {
        return when (language) {
            AppLanguage.TURKISH -> Locale("tr")
            AppLanguage.ENGLISH -> Locale("en")
            AppLanguage.SYSTEM -> {
                val systemLocale = Resources.getSystem().configuration.locales.get(0)
                    ?: Locale.getDefault()
                if (systemLocale.language.equals("tr", ignoreCase = true)) {
                    Locale("tr")
                } else {
                    Locale("en")
                }
            }
        }
    }

    /**
     * Wraps [base] in a [ContextWrapper] that serves localized resources while preserving
     * [base] (e.g., ComponentActivity) in the ContextWrapper chain for owner lookups.
     */
    fun localizedContext(base: Context, language: AppLanguage): Context {
        val locale = resolveLocale(language)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        val configContext = base.createConfigurationContext(config)
        return object : ContextWrapper(base) {
            override fun getResources(): Resources = configContext.resources
            override fun getAssets(): AssetManager = configContext.assets
        }
    }
}
