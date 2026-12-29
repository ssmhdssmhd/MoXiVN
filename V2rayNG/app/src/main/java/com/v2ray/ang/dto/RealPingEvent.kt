package com.v2ray.ang.dto

sealed class RealPingEvent {

    /** Progress of one batch: nodes finished so far, and the size of that batch. */
    data class Progress(val done: Int, val total: Int) : RealPingEvent()

    /** A single server result is available. */
    data class Result(val guid: String, val delayMillis: Long) : RealPingEvent()

    /** The entire batch has finished or been cancelled. */
    data class Finish(val status: String) : RealPingEvent()
}

