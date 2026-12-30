package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.MathNodeView
import com.example.ui.components.parseMathExpression
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.everniaCardBorder
import kotlin.random.Random

data class ProofChallenge(
    val id: String,
    val category: String,
    val title: String,
    val statement: String,
    val hint: String,
    val fullProof: String,
)

object MathProofBank {
    private val curatedProofs = listOf(
        ProofChallenge(
            "alg_1", "Algebra Proof", "Sum of Two Squares Identity",
            "Prove that:  (a + b)² + (a − b)² = 2(a² + b²)",
            "Expand both binomial squares on the LHS separately.",
            "LHS = (a + b)² + (a − b)²\n= (a² + 2ab + b²) + (a² − 2ab + b²)\n= 2a² + 2b²\n= 2(a² + b²) = RHS.  Proved.",
        ),
        ProofChallenge(
            "alg_2", "Algebra Proof", "Difference of Squares",
            "Prove that:  (a + b)² − (a − b)² = 4ab",
            "Expand both squares and carefully subtract the negative sign.",
            "LHS = (a² + 2ab + b²) − (a² − 2ab + b²)\n= a² + 2ab + b² − a² + 2ab − b²\n= 4ab = RHS.  Proved.",
        ),
        ProofChallenge(
            "alg_3", "Algebra Proof", "Zero Sum Cubic Identity",
            "If a + b + c = 0, prove that:  a³ + b³ + c³ = 3abc",
            "Rewrite a + b = −c and cube both sides.",
            "Given: a + b = −c\nCube both sides: (a + b)³ = (−c)³\na³ + b³ + 3ab(a + b) = −c³\nSubstitute (a + b) = −c:\na³ + b³ + 3ab(−c) = −c³\na³ + b³ + c³ = 3abc.  Proved.",
        ),
        ProofChallenge(
            "alg_4", "Algebra Proof", "Reciprocal Square Identity",
            "If x + 1/x = k, prove that:  x² + 1/x² = k² − 2",
            "Square both sides of the given equation.",
            "(x + 1/x)² = k²\nx² + 2(x)(1/x) + 1/x² = k²\nx² + 2 + 1/x² = k²\nx² + 1/x² = k² − 2 = RHS.  Proved.",
        ),
        ProofChallenge(
            "trig_1", "Trigonometry Proof", "Tangent + Cotangent Identity",
            "Prove that:  tanθ + cotθ = secθ · cosecθ",
            "Convert tanθ and cotθ into sinθ and cosθ.",
            "LHS = sinθ/cosθ + cosθ/sinθ\n= (sin²θ + cos²θ) / (sinθ · cosθ)\n= 1 / (sinθ · cosθ)\n= (1/cosθ) · (1/sinθ)\n= secθ · cosecθ = RHS.  Proved.",
        ),
        ProofChallenge(
            "trig_2", "Trigonometry Proof", "Reciprocal Trig Difference",
            "Prove that:  (1 − sinθ)(1 + sinθ) = cos²θ",
            "Use (a − b)(a + b) = a² − b² and the Pythagorean identity.",
            "LHS = 1² − sin²θ = 1 − sin²θ\nSince sin²θ + cos²θ = 1,\n1 − sin²θ = cos²θ = RHS.  Proved.",
        ),
        ProofChallenge(
            "trig_3", "Trigonometry Proof", "Double Angle Tangent Ratio",
            "Prove that:  (1 − cos2A) / sin2A = tanA",
            "Use 1 − cos2A = 2sin²A and sin2A = 2sinA·cosA.",
            "LHS = (2sin²A) / (2sinA · cosA)\nCancel 2sinA:\n= sinA / cosA\n= tanA = RHS.  Proved.",
        ),
        ProofChallenge(
            "trig_4", "Trigonometry Proof", "Secant & Tangent Identity",
            "Prove that:  sec²θ − tan²θ = 1",
            "Rewrite sec²θ = 1/cos²θ and tan²θ = sin²θ/cos²θ.",
            "LHS = 1/cos²θ − sin²θ/cos²θ\n= (1 − sin²θ) / cos²θ\n= cos²θ / cos²θ = 1 = RHS.  Proved.",
        ),
        ProofChallenge(
            "geo_1", "Geometry & Circle", "Central vs Inscribed Angle",
            "Prove that an angle at the center ∠AOB is twice the inscribed angle ∠ACB standing on the same arc AB.",
            "Join C to O and extend to D, then use exterior angle of isosceles triangles △OAC & △OBC.",
            "1. OA = OC (radii) ⇒ ∠OAC = ∠OCA. Exterior ∠AOD = 2∠OCA.\n2. OB = OC (radii) ⇒ ∠OBC = ∠OCB. Exterior ∠BOD = 2∠OCB.\n3. Add both: ∠AOB = 2(∠OCA + ∠OCB) = 2∠ACB.  Proved.",
        ),
        ProofChallenge(
            "geo_2", "Geometry & Circle", "Angle in a Semicircle",
            "Prove that the angle subtended by a diameter AB at any point C on the circumference is 90°.",
            "Apply the central angle theorem to straight angle ∠AOB = 180°.",
            "1. Since AB is a diameter, AOB is a straight line ⇒ ∠AOB = 180°.\n2. Central angle is twice the inscribed angle: ∠AOB = 2∠ACB.\n3. Therefore 2∠ACB = 180° ⇒ ∠ACB = 90°.  Proved.",
        ),
        ProofChallenge(
            "geo_3", "Geometry & Circle", "Opposite Angles of Cyclic Quad",
            "Prove that opposite angles of a cyclic quadrilateral ABCD sum to 180°.",
            "Join center O to B and D and add the two central angles.",
            "1. ∠BAD = ½ (angle BOD) and ∠BCD = ½ (reflex angle BOD).\n2. Add: ∠BAD + ∠BCD = ½ (∠BOD + reflex ∠BOD) = ½ (360°) = 180°.  Proved.",
        ),
        ProofChallenge(
            "logic_1", "Logic Puzzle", "Sum of First n Odd Numbers",
            "Prove that the sum of the first n odd numbers is always a perfect square:  1 + 3 + 5 + … + (2n − 1) = n²",
            "Use the Arithmetic Series formula Sₙ = (n / 2)[2a + (n − 1)d].",
            "Here a = 1, d = 2, terms = n.\nSₙ = (n / 2)[2(1) + (n − 1)(2)]\n= (n / 2)[2 + 2n − 2]\n= (n / 2)(2n) = n².  Proved.",
        ),
        ProofChallenge(
            "logic_2", "Logic Puzzle", "Product of Two Consecutive Integers",
            "Prove that for any integer n,  n(n + 1)  is always divisible by 2 (even).",
            "Split into two cases: n is even or n is odd.",
            "Case 1: If n is even, n = 2k ⇒ n(n+1) = 2k(2k+1), divisible by 2.\nCase 2: If n is odd, n = 2k+1 ⇒ n+1 = 2(k+1), divisible by 2.\nHence n(n+1) is always even.  Proved.",
        ),
    )

    fun generate(category: String, excludeId: String? = null, rng: Random = Random.Default): ProofChallenge {
        // 45% chance to synthesize a brand-new dynamic algebraic or number-logic proof
        val dynamic = when (category) {
            "All", "Algebra Proof" -> if (rng.nextFloat() < 0.45f) buildDynamicAlgebraProof(rng) else null
            "Logic Puzzle" -> if (rng.nextFloat() < 0.55f) buildDynamicLogicProof(rng) else null
            else -> null
        }
        if (dynamic != null) return dynamic

        val pool = curatedProofs
            .filter { category == "All" || it.category == category }
            .let { list -> list.filterNot { it.id == excludeId }.ifEmpty { list } }
        return pool[rng.nextInt(pool.size)]
    }

    private fun buildDynamicAlgebraProof(rng: Random): ProofChallenge {
        val k = rng.nextInt(2, 9)
        val m = rng.nextInt(2, 8)
        val sum = k + m
        val prod = k * m
        return ProofChallenge(
            id = "dyn_alg_${rng.nextInt(100000)}",
            category = "Algebra Proof",
            title = "Factorization Proof",
            statement = "Prove that:  x² + ${sum}x + $prod = (x + $k)(x + $m)",
            hint = "Expand RHS using distribution (FOIL) and collect like terms.",
            fullProof = "RHS = (x + $k)(x + $m)\n= x² + ${m}x + ${k}x + ($k × $m)\n= x² + ${sum}x + $prod = LHS.  Proved.",
        )
    }

    private fun buildDynamicLogicProof(rng: Random): ProofChallenge {
        val a = rng.nextInt(2, 12)
        val b = a + 1
        return ProofChallenge(
            id = "dyn_log_${rng.nextInt(100000)}",
            category = "Logic Puzzle",
            title = "Consecutive Square Gap",
            statement = "Prove without a calculator that:  $b² − $a² = ${a + b}",
            hint = "Apply difference of squares: X² − Y² = (X + Y)(X − Y).",
            fullProof = "LHS = $b² − $a²\n= ($b + $a)($b − $a)\n= (${a + b})(1)\n= ${a + b} = RHS.  Proved.",
        )
    }
}

@Composable
fun MathProofLabTool() {
    val categories = listOf("All", "Algebra Proof", "Trigonometry Proof", "Geometry & Circle", "Logic Puzzle")
    var selectedCat by remember { mutableStateOf("All") }
    var current by remember { mutableStateOf(MathProofBank.generate("All")) }
    var showHint by remember { mutableStateOf(false) }
    var showProof by remember { mutableStateOf(false) }
    var generatedCount by remember { mutableIntStateOf(1) }

    fun nextQuestion(cat: String = selectedCat) {
        current = MathProofBank.generate(cat, excludeId = current.id)
        showHint = false
        showProof = false
        generatedCount++
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Random Math Logic & Proof Generator", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "Practice exam-style \"Prove That\" questions across Algebra, Trigonometry, Circle Theorems & Logic Puzzles.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCat == cat,
                    onClick = {
                        selectedCat = cat
                        nextQuestion(cat)
                    },
                    label = { Text(cat) },
                )
            }
        }

        // Big Generate button
        Button(
            onClick = { nextQuestion() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("proof_generate_button"),
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Generate New Question (#$generatedCount)")
        }

        // Question Card
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "${current.category.uppercase()}  •  ${current.title}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                val statementParts = remember(current.statement) {
                    current.statement.split(Regex(""":\s+"""), limit = 2)
                }
                if (statementParts.size == 2 && (current.statement.contains("/") || current.statement.contains("²") || current.statement.contains("³") || current.statement.contains("θ"))) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = statementParts[0] + ":",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            MathNodeView(
                                node = remember(statementParts[1]) { parseMathExpression(statementParts[1].trim()) },
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 18.sp,
                            )
                        }
                    }
                } else {
                    Text(
                        text = current.statement,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 26.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showHint = !showHint },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("proof_hint_button"),
                    ) {
                        Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showHint) "Hide Hint" else "Reveal Hint")
                    }
                    Button(
                        onClick = { showProof = !showProof },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("proof_reveal_button"),
                    ) {
                        Icon(if (showProof) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showProof) "Hide Proof" else "Full Proof")
                    }
                }

                if (showHint) {
                    HorizontalDivider()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Hint: ${current.hint}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                if (showProof) {
                    HorizontalDivider()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp).horizontalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Step-by-Step Solution", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            current.fullProof.lines().forEach { step ->
                                val cleanStep = step.trim()
                                if (cleanStep.isNotEmpty()) {
                                    val looksLikeMath = cleanStep.startsWith("=") ||
                                        cleanStep.contains("LHS") ||
                                        cleanStep.contains("RHS") ||
                                        cleanStep.contains("/") ||
                                        cleanStep.contains("²") ||
                                        cleanStep.contains("³") ||
                                        cleanStep.contains("½")
                                    if (looksLikeMath && !cleanStep.startsWith("Case ") && !cleanStep.startsWith("1.") && !cleanStep.startsWith("2.") && !cleanStep.startsWith("3.")) {
                                        val parts = cleanStep.split(Regex("""\s{2,}Proved\.$"""))
                                        val expr = parts[0].trim()
                                        androidx.compose.foundation.layout.Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                        ) {
                                            MathNodeView(
                                                node = remember(expr) { parseMathExpression(expr) },
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontSize = 15.5.sp,
                                            )
                                            if (cleanStep.endsWith("Proved.")) {
                                                Text(
                                                    "Proved ✓",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = cleanStep,
                                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
