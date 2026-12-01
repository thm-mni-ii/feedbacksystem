package de.thm.ii.fbs.model.v2.taskprovider

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import tools.jackson.databind.JsonNode

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
data class TaskProviderDTO(
    val id: String,
    val displayName: String,
    val description: String?,
    val icon: String,
    val version: String,
    val evaluationEndpointUrl: String,
    val healthEndpointUrl: String,
    val configUiUrl: String?,
    val solveUiUrl: String?,
    val resultUiUrl: String?,
    val supportedMediaTypes: List<String>,
    val hasSubtasks: Boolean,
    val supportsStagedFeedback: Boolean,
    val configSchema: JsonNode?,
    @get:JsonProperty("isActive")
    @JsonProperty("isActive")
    val isActive: Boolean
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class CreateTaskProviderRequest(
    val id: String,
    val displayName: String,
    val description: String? = null,
    val icon: String,
    val version: String,
    val evaluationEndpointUrl: String,
    val healthEndpointUrl: String,
    val configUiUrl: String? = null,
    val solveUiUrl: String? = null,
    val resultUiUrl: String? = null,
    val supportedMediaTypes: List<String> = emptyList(),
    val hasSubtasks: Boolean = false,
    val supportsStagedFeedback: Boolean = false,
    val configSchema: JsonNode? = null,
    @JsonProperty("isActive")
    val isActive: Boolean = true
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class UpdateTaskProviderRequest(
    val id: String? = null,
    val displayName: String? = null,
    val description: String? = null,
    val icon: String? = null,
    val version: String? = null,
    val evaluationEndpointUrl: String? = null,
    val healthEndpointUrl: String? = null,
    val configUiUrl: String? = null,
    val solveUiUrl: String? = null,
    val resultUiUrl: String? = null,
    val supportedMediaTypes: List<String>? = null,
    val hasSubtasks: Boolean? = null,
    val supportsStagedFeedback: Boolean? = null,
    val configSchema: JsonNode? = null,
    @JsonProperty("isActive")
    val isActive: Boolean? = null
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class ParseManifestRequest(
    @JsonProperty("manifestUrl")
    val manifestUrl: String = ""
)
