package com.rocybyte.weisome.ui

import com.rocybyte.weisome.generated.resources.Res
import com.rocybyte.weisome.generated.resources.app_name
import com.rocybyte.weisome.generated.resources.ic_article_back
import com.rocybyte.weisome.generated.resources.ic_article_copy
import com.rocybyte.weisome.generated.resources.ic_article_preview
import com.rocybyte.weisome.generated.resources.ic_article_source
import com.rocybyte.weisome.generated.resources.ic_article_split
import com.rocybyte.weisome.generated.resources.ic_settings
import com.rocybyte.weisome.generated.resources.ic_text_scale
import com.rocybyte.weisome.generated.resources.ic_ui_scale
import com.rocybyte.weisome.generated.resources.ic_welcome
import com.rocybyte.weisome.generated.resources.settings
import kotlin.test.Test
import kotlin.test.assertNotNull

class ResourceSmokeTest {

    @Test
    /** Verifies Compose resource generation includes the welcome drawable accessor. */
    fun `welcome drawable accessor is generated`() {
        assertNotNull(Res.drawable.ic_welcome)
    }

    @Test
    /** Verifies Compose resource generation includes the application-name accessor. */
    fun `app name string accessor is generated`() {
        assertNotNull(Res.string.app_name)
    }

    @Test
    /** Verifies settings navigation and section artwork generate typed accessors. */
    fun `settings resources are generated`() {
        assertNotNull(Res.drawable.ic_settings)
        assertNotNull(Res.drawable.ic_text_scale)
        assertNotNull(Res.drawable.ic_ui_scale)
        assertNotNull(Res.string.settings)
    }

    @Test
    /** Verifies both shared Compose targets generate accessors for the article toolbar artwork. */
    fun `article toolbar drawables are generated`() {
        assertNotNull(Res.drawable.ic_article_back)
        assertNotNull(Res.drawable.ic_article_copy)
        assertNotNull(Res.drawable.ic_article_source)
        assertNotNull(Res.drawable.ic_article_split)
        assertNotNull(Res.drawable.ic_article_preview)
    }
}
