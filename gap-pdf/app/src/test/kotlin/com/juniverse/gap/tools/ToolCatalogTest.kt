package com.juniverse.gap.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests of the catalog of tools: every tool is well defined and its form is consistent.
 *
 * @author Java Universe
 */
class ToolCatalogTest {

    /**
     * Checks that no two tools share an identifier, since it is the key of the navigation route.
     */
    @Test
    fun toolIdsAreUnique() {
        val ids = ToolCatalog.tools.map { it.id }

        assertEquals(ids.size, ids.toSet().size)
    }

    /**
     * Checks that every tool can be found by its identifier and that an unknown one gives null.
     */
    @Test
    fun byIdFindsEveryToolAndNothingElse() {
        ToolCatalog.tools.forEach { assertEquals(it, ToolCatalog.byId(it.id)) }

        assertNull(ToolCatalog.byId("doesNotExist"))
    }

    /**
     * Checks that every tool has a title and a description to show in the home screen.
     */
    @Test
    fun everyToolHasATitleAndADescription() {
        ToolCatalog.tools.forEach {
            assertTrue("${it.id} title", it.title.isNotBlank())
            assertTrue("${it.id} description", it.description.isNotBlank())
        }
    }

    /**
     * Checks that the form keys of a tool are unique, so one field cannot overwrite another.
     */
    @Test
    fun fieldKeysAreUniqueInsideEachTool() {
        ToolCatalog.tools.forEach { tool ->
            val keys = tool.fields.map { it.key }

            assertEquals("${tool.id} keys", keys.size, keys.toSet().size)
        }
    }

    /**
     * Checks that every `showIf` condition points to a field of the same tool.
     */
    @Test
    fun visibilityConditionsPointToExistingFields() {
        ToolCatalog.tools.forEach { tool ->
            val keys = tool.fields.map { it.key }.toSet()
            tool.fields.mapNotNull { it.showIf }.forEach { condition ->
                assertTrue("${tool.id}: $condition", condition.substringBefore('=') in keys)
            }
        }
    }

    /**
     * Checks that the default of every select is one of its options.
     */
    @Test
    fun selectDefaultsAreAmongTheirOptions() {
        ToolCatalog.tools.flatMap { tool -> tool.fields.map { tool to it } }.forEach { (tool, field) ->
            if (field is Field.Select) {
                assertTrue("${tool.id}.${field.key}", field.options.any { it.first == field.default })
            }
        }
    }

    /**
     * Checks that the default of every number lies inside its range.
     */
    @Test
    fun numberDefaultsAreInsideTheirRange() {
        ToolCatalog.tools.flatMap { tool -> tool.fields.map { tool to it } }.forEach { (tool, field) ->
            if (field is Field.Number) {
                assertTrue("${tool.id}.${field.key}", field.default in field.min..field.max)
            }
        }
    }

    /**
     * Checks that sizes are shown in B, KB or MB.
     */
    @Test
    fun formatSizeUsesTheRightUnit() {
        assertEquals("512 B", formatSize(512))
        assertEquals("1.5 KB", formatSize(1536))
        assertEquals("2.0 MB", formatSize(2L * 1024 * 1024))
        assertNotNull(formatSize(0))
    }
}
