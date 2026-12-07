package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BusinessDef
import com.example.data.model.CareerDef
import com.example.data.model.EducationDef
import com.example.data.model.FameActionDef
import com.example.data.model.GameState
import com.example.data.model.PoliticalOfficeDef
import com.example.data.model.ShitLifeData
import com.example.engine.ConditionEvaluator
import com.example.engine.LifeEngine
import com.example.ui.components.ShitLifeCard
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HotCrimson
import com.example.ui.theme.MintEmerald
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CareersAndEducationScreen(
    data: ShitLifeData,
    state: GameState,
    onEnrollEducation: (EducationDef, String?, Boolean) -> Unit,
    onStudyHarder: () -> Unit,
    onJoinExtracurricular: (String) -> Unit,
    onCheatExam: () -> Unit,
    onDropOut: () -> Unit,
    onApplyCareer: (CareerDef, Boolean) -> Unit,
    onWorkHarder: () -> Unit,
    onAskRaise: () -> Unit,
    onQuitJob: (Boolean) -> Unit,
    onRoyalAction: (String) -> Unit,
    onRunForOffice: (PoliticalOfficeDef) -> Unit,
    onPoliticalAction: (String) -> Unit,
    onStartBusiness: (BusinessDef) -> Unit,
    onManageBusiness: (String) -> Unit,
    onPerformFameAction: (FameActionDef) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(if (state.age < 18) 0 else 1) }
    var selectedMajor by remember { mutableStateOf(data.meta.majors.firstOrNull() ?: "Computer Science") }
    var categoryFilter by remember { mutableStateOf("All") }
    val country = data.countries.firstOrNull { it.id == state.countryId } ?: data.countries.first()

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Education") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Careers") })
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Empire") },
                modifier = Modifier.testTag("tab_empire")
            )
        }

        if (selectedTab == 0) {
            val currentEdu = state.currentEducationId?.let { id -> data.education.firstOrNull { it.id == id } }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    ShitLifeCard(borderColor = ElectricCyan) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = currentEdu?.name ?: "Not Currently Enrolled",
                                style = MaterialTheme.typography.titleLarge,
                                color = ElectricCyan
                            )
                            Text(
                                text = "Education Tier: ${state.educationLevel} • GPA: ${"%.2f".format(state.gpa)}${state.major?.let { " • Major: $it" } ?: ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (state.studentLoan > 0) {
                                Text(
                                    text = "Student Loan Debt: ${LifeEngine.formatMoney(state.studentLoan, country)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = HotCrimson,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            if (currentEdu != null) {
                                LinearProgressIndicator(
                                    progress = { (state.educationYearsCompleted.toFloat() / currentEdu.duration.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Year ${state.educationYearsCompleted} of ${currentEdu.duration}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onStudyHarder,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("study_harder_button")
                                    ) { Text("Study Harder") }
                                    OutlinedButton(
                                        onClick = onCheatExam,
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Cheat Exam") }
                                }
                                if (state.age >= 16) {
                                    OutlinedButton(onClick = onDropOut, modifier = Modifier.fillMaxWidth()) {
                                        Text("Drop Out of School", color = HotCrimson)
                                    }
                                }
                            }
                        }
                    }
                }

                if (currentEdu != null) {
                    item {
                        ShitLifeCard {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Extracurricular Clubs", style = MaterialTheme.typography.titleMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    data.meta.extracurriculars.forEach { ex ->
                                        val joined = state.extracurriculars.contains(ex.id)
                                        FilterChip(
                                            selected = joined,
                                            onClick = { if (!joined) onJoinExtracurricular(ex.id) },
                                            label = { Text(if (joined) "${ex.name} ✓" else ex.name) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (currentEdu == null && state.age >= 18) {
                    item {
                        ShitLifeCard {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Select University Major", style = MaterialTheme.typography.titleMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    data.meta.majors.forEach { m ->
                                        FilterChip(
                                            selected = selectedMajor == m,
                                            onClick = { selectedMajor = m },
                                            label = { Text(m) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(data.education.filter { it.level >= 4 }) { edu ->
                        val eligible = ConditionEvaluator.matches(edu.requirements, state)
                        val tuition = edu.tuition * (country.collegeCost / 10000.0)
                        ShitLifeCard {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(edu.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${LifeEngine.formatMoney(tuition, country)}/yr",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CyberAmber,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Text(
                                    "Duration: ${edu.duration} yrs • Requires Edu Tier ${edu.requirements["education_level"] ?: 0}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onEnrollEducation(edu, if (edu.level == 5) selectedMajor else null, false) },
                                        enabled = eligible,
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Pay Cash") }
                                    OutlinedButton(
                                        onClick = { onEnrollEducation(edu, if (edu.level == 5) selectedMajor else null, true) },
                                        enabled = eligible,
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Student Loan") }
                                }
                            }
                        }
                    }
                }
            }
        } else if (selectedTab == 1) {
            val activeCareer = state.currentCareerId?.let { id -> data.careers.firstOrNull { it.id == id } }
            val categories = listOf("All") + data.careers.map { it.category }.distinct()
            val filtered = data.careers.filter { categoryFilter == "All" || it.category == categoryFilter }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeCareer != null) {
                    item {
                        ShitLifeCard(borderColor = AcidLime) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    activeCareer.promotionPath.getOrElse(state.careerRank) { activeCareer.name },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AcidLime
                                )
                                Text(
                                    "${activeCareer.name} • Rank ${state.careerRank + 1}/${activeCareer.promotionPath.size} • ${LifeEngine.formatMoney(state.salary, country)}/yr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyberAmber,
                                    fontFamily = MonoFontFamily
                                )
                                Text("Job Performance: ${state.jobPerformance}%", style = MaterialTheme.typography.labelMedium)
                                LinearProgressIndicator(
                                    progress = { state.jobPerformance / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onWorkHarder,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("work_harder_button")
                                    ) { Text("Grind Harder") }
                                    OutlinedButton(onClick = onAskRaise, modifier = Modifier.weight(1f)) {
                                        Text("Ask Raise")
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onQuitJob(false) }, modifier = Modifier.weight(1f)) {
                                        Text("Quit Job", color = HotCrimson)
                                    }
                                    if (state.age >= 55) {
                                        Button(onClick = { onQuitJob(true) }, modifier = Modifier.weight(1f)) {
                                            Text("Retire")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text("JOB BOARD (${filtered.size} ROLES)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = categoryFilter == cat,
                                onClick = { categoryFilter = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }

                items(filtered) { career ->
                    val eligible = ConditionEvaluator.matches(career.requirements, state) && !state.inJail
                    val startPay = (career.salaryCurve.firstOrNull() ?: 0.0) * country.salaryScale
                    val topPay = (career.salaryCurve.lastOrNull() ?: 0.0) * country.salaryScale
                    ShitLifeCard {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(career.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${career.category} • Tier ${career.tier}${if (career.partTime) " • Part-Time" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "${LifeEngine.formatMoney(startPay, country)}–${LifeEngine.formatMoney(topPay, country)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MintEmerald,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Text(
                                "Ladder: ${career.promotionPath.joinToString(" → ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onApplyCareer(career, false) },
                                    enabled = eligible,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("apply_career_${career.id}")
                                ) {
                                    Text(if (eligible) "Apply Full-Time" else "Locked")
                                }
                                if (career.partTime) {
                                    OutlinedButton(
                                        onClick = { onApplyCareer(career, true) },
                                        enabled = eligible,
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Side Hustle") }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            SpecialEmpireTab(
                data = data,
                state = state,
                country = country,
                onRoyalAction = onRoyalAction,
                onRunForOffice = onRunForOffice,
                onPoliticalAction = onPoliticalAction,
                onStartBusiness = onStartBusiness,
                onManageBusiness = onManageBusiness,
                onPerformFameAction = onPerformFameAction
            )
        }
    }
}
