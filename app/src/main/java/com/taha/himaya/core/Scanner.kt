package com.taha.himaya.core

/** One unit of checking. Each scanner answers a single question about the device. */
interface Scanner {
    val name: String
    fun scan(): List<Finding>
}
