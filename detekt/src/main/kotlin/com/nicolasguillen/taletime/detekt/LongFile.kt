package com.nicolasguillen.taletime.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import dev.detekt.api.config
import org.jetbrains.kotlin.psi.KtFile

/**
 * A Kotlin file over [allowedLines] lines, counted as `wc -l` does (docs/app.md, "File size"). An agent reads the whole
 * file to change any part of it, so a long file costs every task that touches it. detekt's own LargeClass counts a
 * class's lines only, not a file of top-level composables.
 */
class LongFile(
    config: Config,
) : Rule(config, "A file is longer than allowed: split it along the parts that change on their own.") {
    private val allowedLines: Int by config(DEFAULT_ALLOWED_LINES)

    override fun visitKtFile(file: KtFile) {
        super.visitKtFile(file)
        val text = file.text
        val lines = text.count { it == '\n' } + if (text.isNotEmpty() && !text.endsWith('\n')) 1 else 0
        if (lines > allowedLines) {
            report(
                Finding(
                    Entity.atPackageOrFirstDecl(file),
                    "${file.name} has $lines lines, more than $allowedLines: split it along the parts that change on " +
                        "their own (docs/app.md, \"File size\").",
                ),
            )
        }
    }

    private companion object {
        const val DEFAULT_ALLOWED_LINES = 600
    }
}
