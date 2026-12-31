package com.kyotaah.dinozaki.update

import org.junit.Assert.*
import org.junit.Test

class UpdatePolicyTest {
    @Test fun releaseSelectsOnlyTheRizakiApkAsset() {
        val result = UpdateChecker.parseRelease("""{
            "tag_name":"v1.7.4-dinozaki.4",
            "body":"Landscape improvements",
            "html_url":"https://github.com/Kyotaah/priv-dinozaki/releases/tag/v1.7.4-dinozaki.4",
            "assets":[
                {"id":11,"name":"Rizaki-debug.apk","browser_download_url":"https://github.com/Kyotaah/priv-dinozaki/releases/download/v1.7.4-dinozaki.4/Rizaki-debug.apk","size":100},
                {"id":12,"name":"Other.apk","browser_download_url":"https://github.com/Kyotaah/priv-dinozaki/releases/download/v1.7.4-dinozaki.4/Other.apk","size":100},
                {"id":13,"name":"Rizaki.apk","browser_download_url":"https://github.com/Kyotaah/priv-dinozaki/releases/download/v1.7.4-dinozaki.4/Rizaki.apk","size":2500000}
            ]
        }""")!!
        assertEquals("1.7.4-dinozaki.4", result.version)
        assertEquals(2500000L, result.sizeBytes)
        assertEquals(
            "https://api.github.com/repos/Kyotaah/priv-dinozaki/releases/assets/13",
            result.apkUrl,
        )
    }

    @Test fun privateAssetApiEndpointIsRestrictedToTheConfiguredRepository() {
        assertTrue(UpdateDownloadPolicy.isReleaseAssetUrl(
            "https://api.github.com/repos/Kyotaah/priv-dinozaki/releases/assets/13",
        ))
        assertFalse(UpdateDownloadPolicy.isReleaseAssetUrl(
            "https://api.github.com/repos/another-owner/another-repo/releases/assets/13",
        ))
        assertFalse(UpdateDownloadPolicy.isReleaseAssetUrl(
            "http://api.github.com/repos/Kyotaah/priv-dinozaki/releases/assets/13",
        ))
        assertFalse(UpdateDownloadPolicy.isReleaseAssetUrl(
            "https://evil.example/repos/Kyotaah/priv-dinozaki/releases/assets/13",
        ))
    }

    @Test fun assetRedirectsAcceptOnlyKnownGitHubCdnHosts() {
        assertTrue(UpdateDownloadPolicy.isDownloadHop(
            "https://release-assets.githubusercontent.com/signed/path",
        ))
        assertTrue(UpdateDownloadPolicy.isDownloadHop(
            "https://objects.githubusercontent.com/signed/path",
        ))
        assertFalse(UpdateDownloadPolicy.isDownloadHop(
            "https://evil.example/signed/path",
        ))
    }

    @Test fun versionComparisonStillReadsLegacyRevisionSuffix() {
        assertTrue(UpdateChecker.isNewer("1.7.4-dinozaki.4", "1.7.4-dinozaki.3"))
        assertFalse(UpdateChecker.isNewer("1.7.4-dinozaki.3", "1.7.4-dinozaki.4"))
        assertFalse(UpdateChecker.isNewer("1.7.4-dinozaki.4", "1.7.4-dinozaki.4"))
        assertTrue(UpdateChecker.isNewer("1.7.5-dinozaki.1", "1.7.4-dinozaki.4"))
    }

    @Test fun plainRizakiVersionIsNewerThanThePreviousSuffixedBuild() {
        assertTrue(UpdateChecker.isNewer("1.7.5", "1.7.4-dinozaki.6"))
        assertFalse(UpdateChecker.isNewer("1.7.4-dinozaki.6", "1.7.5"))
    }

    @Test fun oversizedAssetIsNotSelectedForDownload() {
        val result = UpdateChecker.parseRelease("""{"tag_name":"v1.8.0-dinozaki.1","assets":[
            {"id":99,"name":"Rizaki.apk","browser_download_url":"https://github.com/Kyotaah/priv-dinozaki/releases/download/v1.8.0-dinozaki.1/Rizaki.apk","size":999999999999}
        ]}""")!!
        assertNull(result.apkUrl)
        assertEquals(0L, result.sizeBytes)
    }
}
