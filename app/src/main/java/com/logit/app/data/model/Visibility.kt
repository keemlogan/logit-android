package com.logit.app.data.model

enum class Visibility {
    /** Visible only to me. */
    ONLY_ME,

    /** Visible to friends. */
    FRIENDS,

    /** Visible to followers (the default). */
    FOLLOWERS,

    /** Visible to everyone; only PUBLIC appears in Explore. */
    PUBLIC
}
