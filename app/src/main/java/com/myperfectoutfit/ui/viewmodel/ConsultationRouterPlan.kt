package com.myperfectoutfit.ui.viewmodel

import com.google.gson.annotations.SerializedName

data class ConsultationRouterPlan(
    @SerializedName("themes") val themes: List<String> = emptyList(),
    @SerializedName("is_completely_out_of_scope") val isCompletelyOutOfScope: Boolean = false,
    @SerializedName("active_anchor_items") val activeAnchorItems: List<String> = emptyList(),
    @SerializedName("data_requirements") val dataRequirements: List<DataRequirement> = emptyList(),
    @SerializedName("sub_questions_count") val subQuestionsCount: Int = 1
)

data class DataRequirement(
    @SerializedName("source") val source: String?, // "wardrobe" | "history" | "style_rules"
    @SerializedName("category") val category: String?, // "camisas" | "pantalones" | "zapatos" | ...
    @SerializedName("filters") val filters: FilterCriteria?
)

data class FilterCriteria(
    @SerializedName("color") val color: String?,
    @SerializedName("brand_or_query") val brandOrQuery: String?,
    @SerializedName("laundry_status") val laundryStatus: String? // "all" | "available" | "in_laundry"
)
