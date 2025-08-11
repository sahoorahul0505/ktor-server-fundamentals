package com.example.plugins

import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.resources.*
import io.ktor.server.application.*
import io.ktor.server.request.receive
import io.ktor.server.request.receiveChannel
import io.ktor.server.request.receiveMultipart
import io.ktor.server.request.receiveNullable
import io.ktor.server.request.receiveParameters
import io.ktor.server.request.receiveStream
import io.ktor.server.request.receiveText
import io.ktor.server.resources.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.util.cio.writeChannel
import io.ktor.utils.io.copyAndClose
import io.ktor.utils.io.readRemaining
import io.ktor.utils.io.readText
import kotlinx.serialization.Serializable
import java.io.File
import java.io.FileOutputStream

fun Application.configureRouting() {
    install(Resources)
    routing {
        get("/") {
            call.respondText("Hello World!")
        }



        basicPathQueryRouting()
        regexRouting()
        typeSafeRouting()
        simpleInputRouting()
        fileUploadRouting()
        receiveJsonRouting()

        // Form Url Encoded Data (application/x-www-form-encoded)
        formUrlEncodedFormDataRouting()

        // Multipart Form Data (Multipart/form-data)
        multipartFormDataRouting()

        // custom status exception handling
        customStatusHandlingRouting()
    }
}

// Handling routing with path and query parameter
fun Route.basicPathQueryRouting() {
    get("blogs/{id}") {
        // for path extraction
        val id = call.pathParameters["id"]
        // for query feature
        val q1 = call.queryParameters["q1"]
        val q2 = call.queryParameters["q2"]

        call.respond("this is the blog page with id: $id and query1: $q1 and query2: $q2")
    }
}

// Handling Routing with a dynamic path
fun Route.regexRouting() {
    // dynamic endpoint
    get(Regex(".+/regx")) {
        call.respond("This is dynamic endpoint")
    }

    //api/v1/users
    //api/v2/users
    //api/v3/users

    get(Regex("api/(?<apiVersion>v[1-3])/users")) {
        val apiVersion = call.pathParameters["apiVersion"]
        call.respondText("The api version is: $apiVersion")
    }
}

// Handling Type safe routing with @Resources(path = "")
fun Route.typeSafeRouting() {
    // Type safe routing
    get<Articles> { article ->
        // Get all articles ...
        call.respond("List of articles sorted starting from ${article.sort}")
    }

    // this is a query parameter route of type safe routing
    get<Blogs> { blog -> // parent class parameter is works as query parameter
        val sort = blog.sort // extracted the sort query
        call.respond("List of blogs2 sorted starting from $sort")
    }


    // blogs2/123
    get<Blogs.Blog> { blog ->
        // blogs2/123
        val id = blog.id // this comes from data class Blog(val id:Sting)
        // blogs2/123?sort=new
        val sort = blog.parent.sort // this is how to get parent property from a child
        call.respond("Blog with id : $id with sort order : $sort")
    }

    // blogs2/ById?id=123
    delete<Blogs.BlogById> { blogById ->
        val id = blogById.id // extracted the path id
        call.respond("Blog2 with id: $id")
    }
}

// Type safe routing
@Serializable
@Resource("/articles")
class Articles(val sort: String? = "new")

@Resource("/blogs2")
class Blogs(
    // blogs2?sort=123
    val sort: String? = "new" // this will work as a query property
) {
    // blogs/123
    @Resource("/{id}") // whatever inside {} is path parameter
    // same as get("/blogs2/{id}) {}
    data class Blog(
        val parent: Blogs = Blogs(), // create an instance of parent for routing in child
        val id: String // this will work as a path parameter
    )

    // if not use {} in child class path
    // /blogs/ById?id=123
    @Resource("/ById") // this will work as a path
    // the same as delete("/blogs2/ById) {}
    data class BlogById(
        val parent: Blogs = Blogs(),
        val id: String // this will work as a query parameter
    )
}


// Handling simple request from a client
fun Route.simpleInputRouting() {
    // Input as Text
    post("/postText") {
        val post = call.receiveText()
        call.respond("posted : $post")
    }

    // Input as a channel
    post("/channel") {
        val channel = call.receiveChannel()
        val text = channel.readRemaining().readText()
        call.respond("Channel : $text")
    }
}

// Handling file upload request data from a client
fun Route.fileUploadRouting() {
    route("/upload") {
        post("/asByteArray") {
            // first create a file
            val file = File("uploads/sample1.jpg").apply {
                parentFile?.mkdirs()
            }

            // Method 1 using byteArray
            // This is Basic not memory efficient
            // This will take a large amount of memory
            val byteArray = call.receive<ByteArray>() // read an entire file into RAM
            file.writeBytes(byteArray) // write to disk
            call.respond("File uploaded as byteArray is successful")

//            How it works: Reads the entire request body into a ByteArray in memory.

//            Pros:
//            Very simple to implement.
//
//            Cons:
//            Memory-heavy — if the file is large (e.g., 500 MB), it will consume 500 MB of RAM immediately.
//
//            Use Case:
//            Only for small files (e.g., profile pictures <5 MB).

        }

        post("/asStream") {
            val file = File("uploads/sample2.jpg").apply {
                parentFile?.mkdirs()
            }

            // Method 2 using a stream
            // Consumes less memory than ByteArray
            val stream = call.receiveStream() // get InputStream without loading a whole file
            FileOutputStream(file).use { outputStream ->
                stream.copyTo(outputStream, bufferSize = 16 * 1024) // copy in 16 KB chunks
            }
            call.respond("File uploaded as stream is successful")

//            How it works: Gets an InputStream from the request and copies it to the file in small chunks.
//
//            Pros:
//            Much more memory-efficient — only a small buffer (e.g., 16 KB) is in memory at a time.
//
//            Cons:
//            Slightly more code than ByteArray.
//
//            Use Case:
//            Good for medium to large files (e.g., up to a few GB), as it won't blow up memory usage.

        }

        post("/asChannel") {
            val file = File("uploads/sample3.jpg").apply {
                parentFile?.mkdirs()
            }

            // Method 3 as Channel efficient way
            val channel = call.receiveChannel() // receive as ByteReadChannel
            channel.copyAndClose(file.writeChannel()) // async streaming copy
            call.respond("File uploaded as Channel is successful")


//            How it works: Uses Ktor’s coroutine-based ByteReadChannel to read and write asynchronously.

//            Pros:
//            Fully non-blocking and coroutine-friendly.
//            Memory-efficient (like asStream) but also integrates perfectly with Ktor's pipeline.
//            It Can be faster for high-load servers because it avoids blocking I/O threads.
//
//            Cons:
//            Slightly less beginner-friendly if you don’t know Ktor Channels.
//
//            Use Case:
//            Best choice for production apps, especially if you expect many concurrent uploads.

        }
    }
}


// Handling Raw request payload data from a client
fun Route.receiveJsonRouting() {
    post("/products") {
        val product = call.receiveNullable<Product>() ?: return@post call.respond(HttpStatusCode.BadRequest)
        call.respond(product)
    }
}

@Serializable
data class Product(
    val name: String,
    val category: String,
    val price: Float
)

// Handling receives Url Encoding Form Data (application/x-www-form-encoded) from a client
// key value pair
// This is only efficient for Text value not file value
fun Route.formUrlEncodedFormDataRouting() {
    post("/checkout") {
        // First create a formUrlEncodedData receiver with receiveParameter() method
        val formUrlEncodedData = call.receiveParameters()

        // Parameters
        val productId = formUrlEncodedData["productId"]
        val quantity = formUrlEncodedData["quantity"]
        call.respond("The order is successfully placed with productId: $productId & quantity: $quantity")
    }
}


// Handling receives Multipart Form Data (Multipart/form-data) from a client
fun Route.multipartFormDataRouting() {
    post("/postMultipart") {
        // Create a multipart form data receiver with call.receiveMultipart() method
        val multipartFormDataReceiver = call.receiveMultipart(formFieldLimit = 1024*1024*50) // 50 mega byte

        // create a response field
        val field = mutableMapOf<String, MutableList<String>>()

        // handle receiving each part of form data
        multipartFormDataReceiver.forEachPart { partData ->
            when (partData) { // PartData

                // handling text data
                is PartData.FormItem -> {
                    // define a key
                    val key = partData.name ?: return@forEachPart

                    // Respond back to a client
                    field.getOrPut(key = key) {
                        mutableListOf()
                    }.add(partData.value)

                    partData.dispose()
                }

                // handling file data
                is PartData.FileItem -> {
                    // define a key
                    val key = partData.name ?: return@forEachPart
                    // handle file name
                    val fileName = partData.originalFileName ?: return@forEachPart

                    // Respond back to a client
                    field.getOrPut(key = key){
                        mutableListOf()
                    }.add(fileName)

                    // Handle file address
                    val file = File("uploads/$fileName").apply {
                        parentFile?.mkdirs()
                    }
                    partData.provider().copyAndClose(file.writeChannel())
                    partData.dispose()
                }
                is PartData.BinaryChannelItem -> {}
                is PartData.BinaryItem -> {}
            }
        }

        call.respond("Form fields: $field")
    }
}


// Custom Exception Status handling
fun Route.customStatusHandlingRouting(){

    // custom 500 code error - InternalServerError
    post("/customStatus") {
        throw Exception("Database failed to initialize")
    }

    // custom 401 code error - UnAuthorized massage
    post("/customUnAuthorized") {
        call.respond(HttpStatusCode.Unauthorized)
    }

    // custom 400 code error - Bad Request message
    post("/customNotFound"){
        call.respond(HttpStatusCode.NotFound)
    }

    // Http template error massage
    post("/customBadRequestHtml"){
        call.respond(HttpStatusCode.BadRequest)
    }
    post("/customNotFoundHtml"){
        call.respond(HttpStatusCode.NotFound)
    }
    post("/customUnauthorizedHtml"){
        call.respond(HttpStatusCode.Unauthorized)
    }
}


