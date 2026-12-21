package org.carbure.app.features.profile

import retrofit2.HttpException

private const val HTTP_NOT_FOUND = 404

/** Whether the server does not have the route: an older server, whose section is hidden. */
internal fun isMissingRoute(error: Throwable): Boolean = (error as? HttpException)?.code() == HTTP_NOT_FOUND
