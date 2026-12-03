package com.juniverse.gap.pdf.text

import com.juniverse.gap.pdf.model.Block

/**
 * Writes blocks as Markdown.
 *
 * @author Java Universe
 */
object MarkdownWriter {

    /**
     * Renders the blocks as Markdown, keeping consecutive list items together.
     *
     * @param blocks the blocks to render
     * @return the Markdown text
     */
    fun write(blocks: List<Block>): String {
        val out = StringBuilder()
        var previous: Block? = null
        for (block in blocks) {
            val sameList = (previous is Block.Bullet && block is Block.Bullet) ||
                (previous is Block.Numbered && block is Block.Numbered)
            if (previous != null && !sameList) out.append('\n')
            when (block) {
                is Block.Heading -> out.append("#".repeat(block.level)).append(' ').append(block.text).append('\n')
                is Block.Paragraph -> out.append(block.text).append('\n')
                is Block.Bullet -> out.append("- ").append(block.text).append('\n')
                is Block.Numbered -> out.append(block.number).append(". ").append(block.text).append('\n')
                Block.PageBreak -> out.append("---\n")
            }
            previous = block
        }
        return out.toString().trim() + "\n"
    }
}
