package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class GithubStatusPolicyTest {

    @Test
    fun parse_repo_slug_accepts_url_and_slug_forms() {
        assertEquals("Garickbox/DeepApk", GithubStatusPolicy.parseRepoSlug("https://github.com/Garickbox/DeepApk"))
        assertEquals("Garickbox/DeepApk", GithubStatusPolicy.parseRepoSlug("https://github.com/Garickbox/DeepApk.git"))
        assertEquals("Garickbox/DeepApk", GithubStatusPolicy.parseRepoSlug("Garickbox/DeepApk"))
        assertEquals("Garickbox/DeepApk", GithubStatusPolicy.parseRepoSlug("  Garickbox/DeepApk  "))
        assertEquals("a-b_c/d.e-f", GithubStatusPolicy.parseRepoSlug("git@github.com:a-b_c/d.e-f"))
        assertEquals("Garickbox/DeepApk", GithubStatusPolicy.parseRepoSlug("http://github.com/Garickbox/DeepApk/"))
    }

    @Test
    fun parse_repo_slug_rejects_garbage() {
        assertNull(GithubStatusPolicy.parseRepoSlug(""))
        assertNull(GithubStatusPolicy.parseRepoSlug("   "))
        assertNull(GithubStatusPolicy.parseRepoSlug("onlyone"))
        assertNull(GithubStatusPolicy.parseRepoSlug("a/b/c"))
        assertNull(GithubStatusPolicy.parseRepoSlug("a b/c"))
        assertNull(GithubStatusPolicy.parseRepoSlug("https://evil.example.com/a/b"))
    }

    @Test
    fun format_commit_line() {
        val sha = "62344432a8877026e81bb10fb02105fb1aca817f"
        assertEquals(
            "6234443 · 2026-12-15 · Fix runSideQuestion order + EOF whitespace",
            GithubStatusPolicy.formatCommitLine(sha, "2026-12-15T18:26:46Z", "Fix runSideQuestion order + EOF whitespace\n\nbody")
        )
        assertEquals(
            "6234443 · Fix x",
            GithubStatusPolicy.formatCommitLine(sha, "", "Fix x")
        )
    }

    @Test
    fun format_run_line() {
        assertEquals("CI: ✅ success", GithubStatusPolicy.formatRunLine("completed", "success"))
        assertEquals("CI: ❌ failure", GithubStatusPolicy.formatRunLine("completed", "failure"))
        assertEquals("CI: completed", GithubStatusPolicy.formatRunLine("completed", ""))
        assertEquals("CI: completed", GithubStatusPolicy.formatRunLine("completed", null))
        assertEquals("CI: in_progress", GithubStatusPolicy.formatRunLine("in_progress", ""))
        assertEquals("CI: cancelled", GithubStatusPolicy.formatRunLine("completed", "cancelled"))
    }
}
