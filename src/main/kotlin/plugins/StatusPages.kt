package com.example.plugins

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.plugins.statuspages.statusFile
import io.ktor.server.response.respondText


// Custom Status error messages
fun Application.configureStatusPages() {
    install(StatusPages) {

        exception<Throwable> { call, cause ->
            call.respondText(
                "500: ${cause.message}",
                status = HttpStatusCode.InternalServerError
            )
        }

        // custom exception status message
        // override the HttpStatusCode
        status(HttpStatusCode.Unauthorized) { call, code ->
            call.respondText(
                "$code: You are not authorized to access this resource",
                status = HttpStatusCode.Unauthorized
            )
        }

        status(HttpStatusCode.NotFound) { call, code ->
            call.respondText(
                "$code: Content not found",
                status = HttpStatusCode.NotFound
            )
        }

        // Http template error massage
        statusFile(HttpStatusCode.BadRequest, HttpStatusCode.NotFound, HttpStatusCode.Unauthorized, filePattern = "errors/error#.html") // register this in resources package
        // # check the code
    }

}