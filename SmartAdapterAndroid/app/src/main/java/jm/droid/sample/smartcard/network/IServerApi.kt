/*
 * Copyright 2026 The Jmdroid Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package jm.droid.sample.smartcard.network

import jm.droid.lib.smartadapter.parser.DataPayload
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

interface IServerApi {
    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoCore")
    suspend fun demoCore(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoDiff")
    suspend fun demoDiff(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoPaging")
    suspend fun demoPaging(@Body request: PagingRequest): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoHeaderFooter")
    suspend fun demoHeaderFooter(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoStates")
    suspend fun demoStates(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoStatesFailure")
    suspend fun demoStatesFailure(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoInteraction")
    suspend fun demoInteraction(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoTree")
    suspend fun demoTree(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoShowcases")
    suspend fun demoShowcases(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/templates")
    suspend fun templates(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/invalidTemplates")
    suspend fun invalidTemplates(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoDynamicHome")
    suspend fun demoDynamicHome(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoDynamicHomeUpdated")
    suspend fun demoDynamicHomeUpdated(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoDynamicHomeEmpty")
    suspend fun demoDynamicHomeEmpty(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoBatchManagement")
    suspend fun demoBatchManagement(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoStickyGrid")
    suspend fun demoStickyGrid(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoCommentTree")
    suspend fun demoCommentTree(): TemplateResponse

    @Headers("mock:true")
    @POST("jm/droid/lib/servermock/demoCommentTreeUpdated")
    suspend fun demoCommentTreeUpdated(): TemplateResponse
}

data class TemplateResponse(
    val templates: List<DataPayload>,
)

data class PagingRequest(
    val offset: Int,
    val limit: Int,
)
