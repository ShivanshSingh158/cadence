package echo.music.iad1tya.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineArtworkStoreNormalizeTest {
  @Test
  fun normalizesGoogleSizeVariantsToSameKey() {
    val small =
      "https://lh3.googleusercontent.com/abc123XYZ=w120-h120-l90-rj"
    val medium =
      "https://lh3.googleusercontent.com/abc123XYZ=w544-h544-l90-rj"
    val square =
      "https://yt3.googleusercontent.com/abc123XYZ=s1200-c-k-c0x00ffffff-no-rj"
    val heightOnly =
      "https://lh3.ggpht.com/abc123XYZ=h720"

    assertEquals(
      OfflineArtworkStore.normalizeUrl(small),
      OfflineArtworkStore.normalizeUrl(medium),
    )
    assertEquals(
      "https://yt3.googleusercontent.com/abc123XYZ",
      OfflineArtworkStore.normalizeUrl(square),
    )
    assertEquals(
      "https://lh3.ggpht.com/abc123XYZ",
      OfflineArtworkStore.normalizeUrl(heightOnly),
    )
  }

  @Test
  fun normalizesSpotifyAndYtimgQueryVariants() {
    assertEquals(
      "https://i.scdn.co/image/ab67616d0000b273deadbeef",
      OfflineArtworkStore.normalizeUrl("https://i.scdn.co/image/ab67616d0000b273deadbeef?size=lg"),
    )
    assertEquals(
      "https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg",
      OfflineArtworkStore.normalizeUrl("https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg?sqp=123"),
    )
  }
}
