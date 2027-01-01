package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// --- CLINICAL MANEUVERS MODELS & ENGINES ---

data class ClinicalManeuverOption(
    val title: String,
    val dialog: String,
    val feedback: String,
    val allianceChange: Int,
    val resistanceChange: Int,
    val rating: String // "EXCELENTE" | "REGULAR" | "DESACERTADA"
)

data class ResistanceRound(
    val roundIndex: Int,
    val patientUtterance: String,
    val options: List<ClinicalManeuverOption>
)

data class ResistanceScenario(
    val id: String,
    val title: String,
    val patientName: String,
    val diagnosis: String,
    val description: String,
    val keyConcept: String,
    val initialAlliance: Int,
    val initialResistance: Int,
    val rounds: List<ResistanceRound>
)

object ResistanceCatalog {
    val scenarios = listOf(
        ResistanceScenario(
            id = "sebastian",
            title = "Desarme del Ego Intelectualizador",
            patientName = "Sebastián (34 años)",
            diagnosis = "Trastorno Narcisista con Rasgos Obsesivos",
            description = "Paciente con altas capacidades y estatus de exigente ejecutivo. Racionaliza de manera sorda sus estados afectivos utilizando debates académicos para desautorizar e invalidar la competencia del terapeuta.",
            keyConcept = "Alineación Crítica del Ego / Intención Paradójica de Segundo Orden",
            initialAlliance = 45,
            initialResistance = 80,
            rounds = listOf(
                ResistanceRound(
                    roundIndex = 1,
                    patientUtterance = "Entiendo el modelo lineal que propone, doctor. Pero, francamente, me parece un reduccionismo tautológico burdo de mi neurosis compleja. El sufrimiento existencial crónico de un ejecutivo de mis facultades cognitivas dudo que se resuelva con un bucle simplista conductual de estímulo-respuesta. ¿No le cansa empaquetar el alma en frías cajitas de Skinner?",
                    options = listOf(
                        ClinicalManeuverOption(
                            title = "ALINEACIÓN CRÍTICA (MAM-1)",
                            dialog = "Tienes absoluta razón, Sebastián. Sería asombrosamente arrogante para mis limitaciones profesionales intentar reducir la complejidad de tu vida mental a un burdo esquema conductual. Me disculpo por subestimar tu agudeza filosófica. Propongo que seas tú el que guíe la conceptualización terapéutica de las sesiones, así evitamos profanar la singularidad de tu dolor con mi rústico marco de consultorio.",
                            feedback = "MANIOBRA EXCELENTE: Desarme Dialéctico del Control. Al ceder por completo la lucha por la superioridad técnica y disculparte, invalidas de inmediato la transferencia combativa de Sebastián, dejándole sin oponente cognitivo. Su única forma de conservar su control ahora será comenzar a cooperar para no autodestruirse.",
                            allianceChange = 20,
                            resistanceChange = -25,
                            rating = "EXCELENTE"
                        ),
                        ClinicalManeuverOption(
                            title = "JUSTIFICACIÓN CLÍNICA (Técnica)",
                            dialog = "Entiendo perfectamente tu resistencia, Sebastián. No obstante, debes saber que el conductismo es solo un andamiaje operativo riguroso con amplia evidencia. No pretende explicar tu alma en términos filosóficos, sino estructurar soluciones eficaces de reestructuración para que bajes tus niveles de parálisis.",
                            feedback = "MANIOBRA REGULAR: Defensa Técnica de Autoridad. Intentar convencer al paciente o defender los pilares de tu escuela clínica convalida de inmediato su transferencia desafiante: le confirmas que esto es un duelo verbal e intelectual que él puede ganar debido a su velocidad de debate.",
                            allianceChange = 5,
                            resistanceChange = +5,
                            rating = "REGULAR"
                        ),
                        ClinicalManeuverOption(
                            title = "CONFRONTACIÓN DIRECTA (Reactiva)",
                            dialog = "Esta constante e imperiosa necesidad de rebajar mi modelo terapéutico y compararnos intelectualmente es en realidad el reflejo más cristalino de tu trastorno narcisista de la personalidad, Sebastián. Lo utilizas como un enorme escudo de grandiosidad vacía para evitar confesar el miedo que te da sentirte vulnerable.",
                            feedback = "MANIOBRA DESACERTADA: Confrontación Punitiva Prematura. Aunque el análisis sea teóricamente correcto en manuales, dispararle una etiqueta diagnóstica hostil de esta forma devalúa la dignidad del paciente, fracturando la confianza básica.",
                            allianceChange = -20,
                            resistanceChange = +20,
                            rating = "DESACERTADA"
                        )
                    )
                ),
                ResistanceRound(
                    roundIndex = 2,
                    patientUtterance = "Agradezco que reconozca los límites de sus teorías tradicionales, doctor. Menos mal. En todo caso, dudo mucho que alguien que vive atrapado en una dinámica sedentaria de consultorio privado entienda el peso abrumador de tomar decisiones estratégicas de miles de millones de dólares bajo hostilidad corporativa extrema.",
                    options = listOf(
                        ClinicalManeuverOption(
                            title = "RESTRICCIÓN PARADÓJICA (MAM-2)",
                            dialog = "Es de sabios asumir que tienes toda la razón, Sebastián. Es prudente pactar que yo nunca podré comprender integralmente lo que implica ser tú. Por ende, sugiero que nos prohibamos de forma tajante avanzar hacia cualquier meta ambiciosa de mejoría. Mantengamos tu síntoma de reserva y desconfianza intacto; es mil veces más seguro que continúes dudando de mí para que protejas tu jerarquía en la cumbre.",
                            feedback = "MANIOBRA EXCELENTE: Intención Paradójica de Restricción. Prescribir formalmente la resistencia del síntoma (desconfía de mí, sostén tus defensas) ejerce un jaque mate psicológico. Para ejercer su control ahora, Sebastián tendría que desobedecer la prescripción terapéutica, forzándose a abrirse.",
                            allianceChange = 25,
                            resistanceChange = -30,
                            rating = "EXCELENTE"
                        ),
                        ClinicalManeuverOption(
                            title = "REVELACIÓN DE COMPETENCIAS (Defensa)",
                            dialog = "Aunque no dirijo consorcios internacionales, he atendido en mi carrera a decanos, vicepresidentes y directores clave de marcas multinacionales importantes. Al fin y al cabo, la fisiología celular ante el cortisol, las crisis de pánico crónicas y las distorsiones de la cognición humana son exactamente iguales sin importar los números.",
                            feedback = "MANIOBRA REGULAR: Reclamación de Estatus. Exponer tu currículum o justificar tu experiencia estimula su hostilidad competitiva. El paciente lee tu respuesta como debilidad o necesidad de validarte profesionalmente ante sus ojos.",
                            allianceChange = 0,
                            resistanceChange = +10,
                            rating = "REGULAR"
                        ),
                        ClinicalManeuverOption(
                            title = "DESAFÍO TRANSVERSAL (Ataque)",
                            dialog = "Si sinceramente consideras que soy alguien con la mente tan limitada y sedentaria como para no ser digno de tu nivel intelectual, ¿se puede saber por qué continúas viniendo todas las semanas y pagas un honorario privado considerable simplemente para recordarme lo incompetente que te resulto?",
                            feedback = "MANIOBRA DESACERTADA: Devolución Pasivo-Agresiva. Arrojar el resentimiento e interrogar mercantilmente rompe por completo la neutralidad terapéutica del clínico e infirma que el paciente ha logrado desestabilizarte emocionalmente.",
                            allianceChange = -25,
                            resistanceChange = +25,
                            rating = "DESACERTADA"
                        )
                    )
                ),
                ResistanceRound(
                    roundIndex = 3,
                    patientUtterance = "Desconfiar de usted para protegerme... Vaya. Es un reencuadre ingenioso, lo admito. Pero dígame, doctor: si acordamos que mis defensas son infranqueables y mis síntomas de aislamiento necesarios, ¿no estamos simplemente firmando un fracaso asistencial sumamente sofisticado?",
                    options = listOf(
                        ClinicalManeuverOption(
                            title = "VALIDACIÓN DE AUTOPROTECCIÓN (MAM-3)",
                            dialog = "No es un fracaso, Sebastián. Es un respeto sagrado de mi parte hacia la inteligencia biológica de tu autoprotección. Si forzáramos una apertura emocional para la cual tu alma aún no dispone de andamiaje seguro, causaría un estrés devastador de desintegración. Deseo cooperar lealmente con tus barreras de defensa actuales, jamás atacarlas.",
                            feedback = "MANIOBRA EXCELENTE: Reencuadre de Intención Positiva. Al redefinir su 'resistencia desafiante' como 'inteligencia biológica respetable de autoprotección', disuelves la dialéctica hostil del paciente. Al no sentirse juzgado ni forzado, asienta las defensas de forma voluntaria.",
                            allianceChange = 25,
                            resistanceChange = -20,
                            rating = "EXCELENTE"
                        ),
                        ClinicalManeuverOption(
                            title = "DEVOLUCIÓN DE EXIGENCIA (Directiva)",
                            dialog = "El fracaso ocurrirá únicamente si decides persistir de forma terca en sabotear cada herramienta práctica de restauración que acordamos y si dejas de lado los cuestionarios cognitivos que te encargo para el hogar. El control real de que esta terapia logre su éxito depende exclusivamente de ti.",
                            feedback = "MANIOBRA REGULAR: Rigidez Normativa. Devolver la responsabilidad con un tono severo rompe la atmósfera lúdica de sintonía relacional del juego clínico y estimula las ganas del paciente de demostrarte que él manda sobre el éxito.",
                            allianceChange = 5,
                            resistanceChange = +10,
                            rating = "REGULAR"
                        ),
                        ClinicalManeuverOption(
                            title = "ABANDONO ASISTENCIAL (Derrotismo)",
                            dialog = "Tal vez tengas razón, Sebastián. Es muy posible que tus introyecciones tempranas de autosuficiencia y grandiosidad narcisista sean tan refractarias y consolidadas en el carácter que excedan por completo los alcances limitados del arsenal científico de la terapia breve de nuestro siglo.",
                            feedback = "MANIOBRA DESACERTADA: Derrotismo Clínico. Declarar al paciente como un caso intratable destruye la esperanza asistencial básica. Su desesperanza se consolida de forma iatrogénica por sanción de la autoridad.",
                            allianceChange = -30,
                            resistanceChange = +35,
                            rating = "DESACERTADA"
                        )
                    )
                )
            )
        ),
        ResistanceScenario(
            id = "sofia",
            title = "Desvío Evasivo de Foco & Seducción",
            patientName = "Sofía (28 años)",
            diagnosis = "Estructura Histriónica / Trastorno de Límite Sutil",
            description = "Evasión extrema de la intimidad emocional. Seduce relacionalmente al clínico con cumplidos e hipérboles emotivas y recurre a dramas anecdóticos banales de su entorno para no ingresar en el vacío afectivo de su infancia.",
            keyConcept = "Calidez de Acogimiento con Metacomunicación Coherente del Proceso",
            initialAlliance = 60,
            initialResistance = 70,
            rounds = listOf(
                ResistanceRound(
                    roundIndex = 1,
                    patientUtterance = "¡Ay, doctor! ¡Antes de que empecemos, necesito decirle que hoy se ve absolutamente radiante! Qué sobriedad de traje... Tiene usted una paz infinita en esta oficina. De verdad, ojalá los hombres de mi vida tuvieran un tercio de su madurez mental y su nobleza. Me siento infinitamente a salvo aquí.",
                    options = listOf(
                        ClinicalManeuverOption(
                            title = "METACOMUNICACIÓN (MAM-4)",
                            dialog = "Agradezco profundamente tus gentiles palabras, Sofía; se siente reconfortante recibirlas en la consulta. Al mismo tiempo, noto que hoy inicias de inmediato iluminando mi serenidad. Me pregunto de forma honesta si centrar tu mirada en mí es un escudo inteligente de tu psique para postergar el abordaje de aquel dolor tan inmenso con el que cerramos la sesión anterior.",
                            feedback = "MANIOBRA EXCELENTE: Metacomunicación del Proceso Aquí y Ahora. Aceptas genuinamente el elogio para resguardar la alianza cálida, pero utilizas la metacomunicación clínica para reorientar suave y firmemente el foco hacia su mundo interno, evitando la trampa de la seducción desvíadora.",
                            allianceChange = 25,
                            resistanceChange = -20,
                            rating = "EXCELENTE"
                        ),
                        ClinicalManeuverOption(
                            title = "INDUCCIÓN AL DRAMA (Evasión)",
                            dialog = "Muchas gracias por tu amable cumplido, Sofía; me halagas bastante. Cuéntame entonces sobre esos hombres de tu vida cotidiana actual: ¿pasó algo en estos últimos días con tu actual pareja que haya puesto en evidencia esa falta de madurez y agitación de la que me hablas?",
                            feedback = "MANIOBRA REGULAR: Colusión con el Desvío Evasivo. Caer de inmediato en la trampa del elogio y redirigir la sesión a los temas de su entorno anecdótico convalida su defensa histriónica de dispersar el foco del dolor real.",
                            allianceChange = 15,
                            resistanceChange = +10,
                            rating = "REGULAR"
                        ),
                        ClinicalManeuverOption(
                            title = "REPRESIÓN REGIDA (Punitiva)",
                            dialog = "Sofía, te recuerdo amablemente que nos encontramos en un dispositivo psicoterapéutico formal de encuadre profesional rígido. Los comentarios de carácter adulador y estetizante sobre el físico o la vestimenta del clínico resultan impropios y deben ser evitados.",
                            feedback = "MANIOBRA DESACERTADA: Punición Fría del Límite. Las personalidades histriónicas codifican la rigidez fría del analista como un rechazo afectivo devastador del progenitor. Dispara una desregulación inmensa o defensa extrema de abandono.",
                            allianceChange = -20,
                            resistanceChange = +25,
                            rating = "DESACERTADA"
                        )
                    )
                ),
                ResistanceRound(
                    roundIndex = 2,
                    patientUtterance = "¿Dolor de la sesión pasada? Ay, doctor, ya ni me acuerdo, de verdad. Prefiero no reabrir heridas viejas del pasado que huelen feo. Yo elijo reír y brillar ante los problemas. ¡Aunque ayer casi me muero porque mi mejor amiga no me arrobó en su Instagram de cumpleaños e hice un llanto espantoso en el baño! ¡Un desprecio espantoso!",
                    options = listOf(
                        ClinicalManeuverOption(
                            title = "CONFRONTACIÓN DE ANTÍTESIS (MAM-5)",
                            dialog = "Es fascinante contrastar tu discurso, Sofía: por un lado formulas el valiente lema de brillar, sonreír frente a todo y descartar el ayer, pero por otro lado, un desvío tan efímero como la notificación de un cumpleaños te gatilla un llanto espantoso de colapso en soledad. Me pregunto si el brillo incesante de tu sonrisa es el hermoso escudo de protección con el que impides que el exterior note lo frágil, asustada e increíblemente sola que te sientes por dentro.",
                            feedback = "MANIOBRA EXCELENTE: Confrontación Socrática Compasiva. Señalas la contradicción estructural (brillar vs vaciarse por el Instagram) sin enjuiciarla moralmente, sino validándola de manera afectiva como un 'hermoso escudo protector', facilitando el acceso al dolor verdadero.",
                            allianceChange = 25,
                            resistanceChange = -25,
                            rating = "EXCELENTE"
                        ),
                        ClinicalManeuverOption(
                            title = "CONVALIDACIÓN ANECDÓTICA (Empatía)",
                            dialog = "Entiendo perfectamente que te dolió esa actitud de su parte. Excluirte de forma visible en las redes sociales en épocas modernas es una conducta narcisista por parte de tu amiga que lógicamente desencadena heridas de invalidación relacional inmediata en tus esquemas.",
                            feedback = "MANIOBRA REGULAR: Empatía Anecdótica Superficial. Es ético validar el dolor periférico del paciente, pero al concentrar tu batería analítica en evaluar el carácter de la amiga o Instagram, participas activamente de su defensa de eludir la profundidad biográfica.",
                            allianceChange = 10,
                            resistanceChange = +10,
                            rating = "REGULAR"
                        ),
                        ClinicalManeuverOption(
                            title = "CALIFICACIÓN DE PATOLOGÍA (Intelectual)",
                            dialog = "Llamar desprecio espantoso y colapsar de esa forma histriónica por no ser arrobada es una muestra dramática de inestabilidad anímica e infantilismo del ego, Sofía. Estás exagerando el micro-evento para evadir el verdadero dolor estructural con el que cerramos la semana pasada.",
                            feedback = "MANIOBRA DESACERTADA: Humillación Diagnóstica. Llamar humillantemente 'infantilismo' o 'comportamiento histriónico' a la catarsis del paciente devalúa su emoción real, provocando altos índices de hostilidad y retracción de confianza.",
                            allianceChange = -25,
                            resistanceChange = +30,
                            rating = "DESACERTADA"
                        )
                    )
                ),
                ResistanceRound(
                    roundIndex = 3,
                    patientUtterance = "(Se queda inmóvil en silencio unos instantes, mordiéndose el labio inferior, y sus ojos se empañan de lágrimas genuinas)... Nadie me había dicho nunca que brillar es mi escudo contra la soledad. Odio que me vean vulnerable o rota, doctor. Si no llamo la atención, si no soy la favorita de alguien en el salón... siento que desaparezco. Que soy invisible y a nadie le importo.",
                    options = listOf(
                        ClinicalManeuverOption(
                            title = "SOSTÉN DE ALIANZA REPARADORA (MAM-6)",
                            dialog = "Quédate ahí un segundo, Sofía, respira con calma. Permítete sostener esa tristeza tan profunda y legítima. Ese miedo aterrador a desaparecer es desgarrador, pero hoy no estás sola en este cuarto con él. Yo te veo íntegramente y con total claridad. No eres una sombra transparente aquí, y no necesitas brillar de manera forzada para custodiar tu inmenso valor ante mis ojos en esta consulta.",
                            feedback = "MANIOBRA EXCELENTE: Experiencia Emocional Correctora y Sostén Relacional. Validas el miedo nuclear (abandono/invisibilidad) mediante la sintonía relacional del clínico en el aquí y el ahora. Esto desarma por completo la máscara histriónica sustituyéndola por una alianza genuina.",
                            allianceChange = 30,
                            resistanceChange = -30,
                            rating = "EXCELENTE"
                        ),
                        ClinicalManeuverOption(
                            title = "INTELECTUALIZACIÓN COGNITIVA (Estructura)",
                            dialog = "Ese pavor terrible a la invisibilidad corresponde exactamente con los esquemas desadaptativos de abandono y devaluación que postula Jeffrey Young. Saquemos lápiz y papel para anotar tus distorsiones de filtraje mental e invalidación subjetiva para empezar a reestructurarlas desde hoy.",
                            feedback = "MANIOBRA REGULAR: Formalismo Rígido Prematuro. Tratar de reestructurar de manera analítica de lápiz y papel en medio de un momento de catarsis emocional genuina ahoga el afecto corrector y vuelve a forzar la defensa defensiva intelectual.",
                            allianceChange = 5,
                            resistanceChange = +10,
                            rating = "REGULAR"
                        ),
                        ClinicalManeuverOption(
                            title = "SARCASMO DESVELADOR (Retorsión)",
                            dialog = "Bueno, por fin dejas a un lado la comedia y la actuación escénica, Sofía, y te dignas a llorar con lágrimas de verdad. Ya era hora; ahora considero que sí podemos dar comienzo formal a la terapia científica seria que tanto te urge.",
                            feedback = "MANIOBRA DESACERTADA: Indignación Intelectual Sarcástica. Etiquetar su llanto verdadero como 'el fin de la comedia escénica' es un acto punitivo de violencia relacional inmensa que destruye todo el puente empático y humilla irreparablemente su nucleo afectivo.",
                            allianceChange = -35,
                            resistanceChange = +35,
                            rating = "DESACERTADA"
                        )
                    )
                )
            )
        ),
        ResistanceScenario(
            id = "mateo",
            title = "Encuadre Hostil Coercitivo",
            patientName = "Mateo (41 años)",
            diagnosis = "Estructura Negativista / Trastorno de Oposición Desafiante",
            description = "Paciente obligado por intervención jurídica y conyugal bajo devaluación de la terapia. Desafía el encuadre clínico, cataloga la terapia de charlatanería mercantilista y agrede la idoneidad del terapeuta.",
            keyConcept = "Devolución Abrupta de Autonomía Sometida (Anulación del Blanco Coercitivo)",
            initialAlliance = 30,
            initialResistance = 90,
            rounds = listOf(
                ResistanceRound(
                    roundIndex = 1,
                    patientUtterance = "Mire, seré franco. Yo no elegí sentarme en este sillón ridículo. Vengo obligado porque mi mujer amenazó con quitarme el acceso a mis hijos si no hacía 'terapia de control de ira'. Esto de la psicología me parece un negocio mercantilista de charlatanes inútiles que se llenan los bolsillos inventando traumas. Así que dígame de una vez qué ridículo payaso o ejercicio de respiración tonto tengo que firmarle para que me dé el informe rápido y me largue.",
                    options = listOf(
                        ClinicalManeuverOption(
                            title = "DEVOLUCIÓN DE LIBERTAD (MAM-7)",
                            dialog = "Comprendo perfectamente, Mateo. Debe ser sumamente irritante y humillante estar de cuerpo presente en una sala bajo extorsión oculta legal. Déjame facilitarte esto: yo no tengo el más mínimo interés en retener de forma forzada a alguien que detesta mi vocación. Si decides que esta sesión es inútil y deseas marcharte ahora mismo por esa puerta, te deseo el mejor de los días. No voy a mentir en un documento formal, pero tú tienes el control absoluto y soberano sobre tu dinero, tu libre albedrío y tus decisiones.",
                            feedback = "MANIOBRA EXCELENTE: Desarme Defensivo de Coerción Socrática. Al devolverle la completa autonomía de marcharse y negarte a coludir con su extorsión/mentiras, retiras de golpe el blanco contra el que combatiría. Para mantener el control estratégico de su vida, ahora Mateo debe decidir libremente permanecer en la terapia de forma voluntaria.",
                            allianceChange = 30,
                            resistanceChange = -35,
                            rating = "EXCELENTE"
                        ),
                        ClinicalManeuverOption(
                            title = "APELACIÓN A LAS CONSECUENCIAS (Pautas)",
                            dialog = "Entiendo perfectamente tu enojo ante la situación, Mateo, pero la orden de ley y los códigos de visitas son obligatorios de transitar si de verdad quieres seguir viendo de cerca a tus niños. Te sugiero que hagamos un esfuerzo bilateral colaborativo de contención para que el proceso sea rápido y fluido.",
                            feedback = "MANIOBRA REGULAR: Colusión con el Control Externo. Reforzar el marco punitivo del tribunal o de la esposa sitúa al terapeuta como un verdugo burocrático más del paciente, clausurando cualquier posibilidad de alianza genuina.",
                            allianceChange = 5,
                            resistanceChange = +5,
                            rating = "REGULAR"
                        ),
                        ClinicalManeuverOption(
                            title = "CONTRAATRAQUE DIAGNÓSTICO (Hostil)",
                            dialog = "Esa preocupante actitud desafiante, violenta y paranoica con la que entras agresiéndome sin motivos racionales es precisamente la razón por la cual tu cónyuge decidió divorciarse e interponer recursos legales cautelares, Mateo. ¿No te das cuenta de que dejas enormes motivos de alarma?",
                            feedback = "MANIOBRA DESACERTADA: Violación Simétrica de Impulso. Validar el prejuicio paranoico de Mateo atacando su carácter de entrada desata un escalamiento de ira en consulta o gatilla un abandono destructivo en ese mismo instante.",
                            allianceChange = -20,
                            resistanceChange = +20,
                            rating = "DESACERTADA"
                        )
                    )
                ),
                ResistanceRound(
                    roundIndex = 2,
                    patientUtterance = "(Se queda inmóvil en el asiento, sorprendido por la desmilitarización del encuadre)... Bueno, puf, de acuerdo. Tampoco soy tonto; si me marcho ahora mi esposa presentará la demanda ejecutoria de inmediato. Me quedo. Pero no espere que me trague sus novelas curativas o que complete ridículos cuadernillos infantiles coloreando emociones de colores.",
                    options = listOf(
                        ClinicalManeuverOption(
                            title = "TRATO INSTRUMENTAL REENCUADRADO (MAM-8)",
                            dialog = "Trato hecho, Mateo. Me parece una decisión pragmática, sensata y digna. Acordemos una pauta formal de trabajo desde hoy: en este gabinete queda terminantemente prohibido hablar de emociones infantiles, de colorear libretas o de espiritualidades abstractas. Nuestra labor de consultoría será enteramente instrumental: analizar de forma fría tácticas eficaces de comunicación de negociación familiar para que neutralices las demandas judiciales de tu esposa y te reencuentres con tus hijos.",
                            feedback = "MANIOBRA EXCELENTE: Tratamiento Pragmático-Instrumental con Exclusión Sintomática. Validas su exclusión emocional y redefines los objetivos del tratamiento bajo sus propios intereses utilitarios (estrategia legal, hijos), constituyendo una sólida alianza estratégica operativa de trabajo clínico.",
                            allianceChange = 30,
                            resistanceChange = -25,
                            rating = "EXCELENTE"
                        ),
                        ClinicalManeuverOption(
                            title = "DECLARACIÓN CIENTÍFICA (Metódica)",
                            dialog = "Entiendo tus reparos con la pseudo-ciencia, Mateo; comparto tu rigor. No obstante, los autorregistros conductuales cuantitativos de pensamientos distorsionados son el núcleo metodológico con aval empírico de la APA para domar los desbordes impulsivos de ira.",
                            feedback = "MANIOBRA REGULAR: Pedantería Cientificista. Apelar al rigor metodológico de la psicología empírica ante un rebelde negativista solo le reafirma que eres un dogmático atrapado en la pauta corporativa incapaz de sintonizar de veras.",
                            allianceChange = 0,
                            resistanceChange = +10,
                            rating = "REGULAR"
                        ),
                        ClinicalManeuverOption(
                            title = "CHANTEJE SOCIO-AFECTIVO (Amenaza)",
                            dialog = "Si te encierras de esa manera tan soberbia, infantil y rígida a interactuar con las metodologías científicas que diseñé con esmero para ayudarte, dudo seriamente que logres superar tus incidentes violentos, dándole la victoria definitiva a tu esposa ante el juez.",
                            feedback = "MANIOBRA DESACERTADA: Chantaje de Consecuencias. Sancionar al paciente usando sus hijos como amenaza destructiva erosiona de cuajo el encuadre ético de confianza y consolida un rencor relacional transferencial incurable.",
                            allianceChange = -25,
                            resistanceChange = +30,
                            rating = "DESACERTADA"
                        )
                    )
                ),
                ResistanceRound(
                    roundIndex = 3,
                    patientUtterance = "Es usted un profesional extraño, ¿sabe? Pensé que vendría a meterme sermones morales o a darme palmadas condescendientes como papá sobre ser sensible. Analizar esto como un plan táctico de operaciones... me cuadra. Pero dígame: ¿por qué me ayuda si sabe perfectamente que detesto con furia todo su gremio clínico?",
                    options = listOf(
                        ClinicalManeuverOption(
                            title = "CONGRUENCIA REAL SINCERA (MAM-9)",
                            dialog = "Porque respeto enormemente tu lucidez pragmática para resguardar a tus hijos, Mateo. Mi profesión suele pecar de dogmatismo pontificador, pero mi misión no es reformar tu brújula moral íntima ni agradarle a tu ego, sino brindarte recursos técnicos de alto calibre de comunicación pragmática para que restablezcas tu tranquilidad operativa y tu soberanía de vida.",
                            feedback = "MANIOBRA EXCELENTE: Congruencia Radical e Incondicionalidad Instrumental. Al justificar tu labor asistencial en el reconocimiento de su inteligencia protectora familiar en lugar de doctrinas éticas condescendientes, disuelves los últimos núcleos de suspicacia y consolidación paranoica, sellando un lazo asistencial indisoluble.",
                            allianceChange = 30,
                            resistanceChange = -15,
                            rating = "EXCELENTE"
                        ),
                        ClinicalManeuverOption(
                            title = "APELACIÓN AL DEBER (Formalidad)",
                            dialog = "Todos los seres humanos poseen la dignidad inherente de recibir soporte en momentos de crisis familiar severa. Mi juramento ético y profesional me obliga deontológicamente a asistir a todo ciudadano, independientemente de sus sesgos clínicos iniciales contra mi disciplina.",
                            feedback = "MANIOBRA REGULAR: Formalismo Deontológico. Aunque es ético, se codifica como un discurso corporativo algo seco, distante y artificial, perdiendo la inmensa rampa de sintonía estrecha y autenticidad alcanzada con Mateo.",
                            allianceChange = 5,
                            resistanceChange = +5,
                            rating = "REGULAR"
                        ),
                        ClinicalManeuverOption(
                            title = "CHISPA MERCANTIL (Sarcasmo)",
                            dialog = "Bueno, para ser totalmente honestos, Mateo: lo hago porque me pagas una tarifa privada bastante decente al final de cada sesión de consultoría, y mi pasatiempo es descifrar mentes complejas y cabezotas como la tuya.",
                            feedback = "MANIOBRA DESACERTADA: Mercantilismo Cínico. Mostrar una postura cínica de ego enfocado en los honorarios monetarios invalida la calidez humana, reactivando de forma veloz su suspicacia de que eres un charlatán inmoral o un mercenario clínico.",
                            allianceChange = -15,
                            resistanceChange = +15,
                            rating = "DESACERTADA"
                        )
                    )
                )
            )
        )
    )
}

@Composable
fun TherapeuticResistanceManeuversView(onBack: () -> Unit) {
    var activeScenario by remember { mutableStateOf<ResistanceScenario?>(null) }
    var currentRoundIndex by remember { mutableStateOf(1) } // 1, 2, 3
    var allianceLevel by remember { mutableStateOf(50) } // 0 - 100
    var resistanceLevel by remember { mutableStateOf(50) } // 0 - 100
    var selectedOptionIndex by remember { mutableStateOf<Int?>(null) }
    var isRoundEvaluated by remember { mutableStateOf(false) }
    var evaluationFeedback by remember { mutableStateOf("") }
    
    // Logs for final tactical report
    val roundLog = remember { mutableStateListOf<String>() }
    var totalExcelentes by remember { mutableStateOf(0) }
    var totalRegulares by remember { mutableStateOf(0) }
    var totalDesacertadas by remember { mutableStateOf(0) }
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        // TOOLBAR HEADER
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (activeScenario != null) {
                        activeScenario = null
                    } else {
                        onBack()
                    }
                },
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF18181B))
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack, 
                    contentDescription = "Atrás", 
                    tint = Color.White, 
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = "GABINETE EXCLUSIVO DE INTERVENCIÓN", 
                    fontSize = 8.sp, 
                    letterSpacing = 1.2.sp, 
                    color = Color.Gray, 
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (activeScenario != null) "Laboratorio de Maniobras Clínicas" else "Gabinete de Resistencia Clínica", 
                    fontSize = 17.sp, 
                    color = Color.White, 
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        if (activeScenario == null) {
            // SCENARIO SELECTION LIST
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0C0C0F))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ALTO RENDIMIENTO: CONTRARRESTO SINTOMÁTICO",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                letterSpacing = 0.8.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Bienvenido al laboratorio avanzado clínico de sintonía, contención y manejo táctico relacional. Un dispositivo exclusivo de alto rendimiento diseñado para entrenar las maniobras de élite (prescripción paradójica, metacomunicación de proceso, alineación del ego y exclusión del blanco reconstructivo) frente a estructuras de resistencia de difícil manejo.",
                            fontSize = 10.5.sp,
                            color = Color(0xFFA1A1AA),
                            lineHeight = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "SELECCIONE HISTORIAL CLÍNICO DE ENTRENAMIENTO", 
                    fontSize = 10.sp, 
                    fontWeight = FontWeight.ExtraBold, 
                    color = Color.Gray,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                ResistanceCatalog.scenarios.forEach { scenario ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0F0F12))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                            .clickable {
                                activeScenario = scenario
                                currentRoundIndex = 1
                                allianceLevel = scenario.initialAlliance
                                resistanceLevel = scenario.initialResistance
                                selectedOptionIndex = null
                                isRoundEvaluated = false
                                evaluationFeedback = ""
                                totalExcelentes = 0
                                totalRegulares = 0
                                totalDesacertadas = 0
                                roundLog.clear()
                            }
                            .padding(20.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = scenario.patientName.uppercase(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.White.copy(alpha = 0.10f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "NIVEL DE EXIGENCIA ALTA",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.LightGray
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = scenario.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = scenario.diagnosis,
                                fontSize = 11.sp,
                                color = Color.Gray,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = scenario.description,
                                fontSize = 10.sp,
                                color = Color(0xFFA1A1AA),
                                lineHeight = 14.sp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Divider(color = Color.White.copy(alpha = 0.05f))
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "MANIOBRA CORE: ${scenario.keyConcept}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(40.dp))
            }
        } else {
            // ACTIVE SCENARIO SIMULATION SESSION
            val scenario = activeScenario!!
            val currentRound = scenario.rounds.firstOrNull { it.roundIndex == currentRoundIndex }
            val isScenarioFinished = currentRoundIndex > scenario.rounds.size || currentRound == null

            if (!isScenarioFinished && currentRound != null) {
                // GAME IN PROGRESS VIEW
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 24.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // SESSION STATUS BAR
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0A0A0C))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("PACIENTE ACTIVO", fontSize = 8.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            Text(scenario.patientName, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Black)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("TURNO / CORTE DE SESIÓN", fontSize = 8.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            Text("RONDA #$currentRoundIndex DE 3", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // CLINICAL METRIC GAUGES
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0F0F12))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("ALIANZA DE RAPPORT", fontSize = 8.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                    Text("$allianceLevel%", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = allianceLevel.toFloat() / 100f,
                                    modifier = Modifier.fillMaxWidth().height(4.dp),
                                    color = Color.White,
                                    trackColor = Color.White.copy(alpha = 0.15f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (allianceLevel >= 75) "Sintonía de Élite Intacta" else if (allianceLevel >= 45) "Resguardo Dialéctico Estable" else "Ruptura de Alianza Crítica",
                                    fontSize = 8.sp,
                                    color = if (allianceLevel >= 75) Color.White else if (allianceLevel >= 45) Color(0xFFB3B3B3) else Color(0xFF71717A),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0F0F12))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("RESISTENCIA FOCAL", fontSize = 8.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                    Text("$resistanceLevel%", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = resistanceLevel.toFloat() / 100f,
                                    modifier = Modifier.fillMaxWidth().height(4.dp),
                                    color = if (resistanceLevel > 70) Color(0xFF71717A) else if (resistanceLevel > 40) Color(0xFFB3B3B3) else Color.White,
                                    trackColor = Color.White.copy(alpha = 0.15f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (resistanceLevel >= 75) "Bloqueo Clínico Severo" else if (resistanceLevel >= 45) "Barreras Moderadas" else "Defensas Disueltas",
                                    fontSize = 8.sp,
                                    color = if (resistanceLevel >= 75) Color(0xFF71717A) else if (resistanceLevel >= 45) Color(0xFFB3B3B3) else Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        "DISCURSO EMITIDO POR EL PACIENTE EN SESIÓN:", 
                        fontSize = 9.sp, 
                        fontWeight = FontWeight.Bold, 
                        color = Color.LightGray,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // SPEECH BUBBLE
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF131317))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                            .padding(16.dp)
                    ) {
                        Row {
                            Text(
                                text = "“",
                                fontSize = 32.sp,
                                fontFamily = FontFamily.Serif,
                                color = Color.DarkGray,
                                modifier = Modifier.padding(bottom = 4.dp, end = 6.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = currentRound.patientUtterance,
                                fontSize = 11.5.sp,
                                color = Color.White,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    
                    if (!isRoundEvaluated) {
                        Text(
                            "SELECCIONAR MANIOBRA CLÍNICA DE CONTRARRESTO:", 
                            fontSize = 9.sp, 
                            fontWeight = FontWeight.Bold, 
                            color = Color.LightGray,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        currentRound.options.forEachIndexed { idx, option ->
                            val isSelected = selectedOptionIndex == idx
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Color.White else Color(0xFF09090C))
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        selectedOptionIndex = idx
                                    }
                                    .padding(14.dp)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = option.title,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (isSelected) Color.Black else Color.Gray,
                                            letterSpacing = 1.sp
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Elegido",
                                                tint = Color.Black,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = option.dialog,
                                        fontSize = 11.sp,
                                        color = if (isSelected) Color.Black else Color.White,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                val selectedIdx = selectedOptionIndex
                                if (selectedIdx != null) {
                                    val option = currentRound.options[selectedIdx]
                                    allianceLevel = (allianceLevel + option.allianceChange).coerceIn(0, 100)
                                    resistanceLevel = (resistanceLevel + option.resistanceChange).coerceIn(0, 100)
                                    
                                    when (option.rating) {
                                        "EXCELENTE" -> totalExcelentes++
                                        "REGULAR" -> totalRegulares++
                                        "DESACERTADA" -> totalDesacertadas++
                                    }
                                    
                                    roundLog.add("Ronda $currentRoundIndex: Elegido [${option.title}] - Calificación: ${option.rating}\nImpacto: Alianza: ${if (option.allianceChange >= 0) "+" else ""}${option.allianceChange}%, Resistencia: ${if (option.resistanceChange >= 0) "+" else ""}${option.resistanceChange}%")
                                    evaluationFeedback = option.feedback
                                    isRoundEvaluated = true
                                }
                            },
                            enabled = selectedOptionIndex != null,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black, disabledContainerColor = Color(0xFF1F1F24), disabledContentColor = Color.Gray),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("EJECUTAR MANIOBRA CLÍNICA", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        val selectedIdx = selectedOptionIndex ?: 0
                        val chosenOption = currentRound.options[selectedIdx]

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0F0F12))
                                .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(12.dp))
                                .padding(16.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (chosenOption.rating == "EXCELENTE") Icons.Default.CheckCircle else Icons.Default.Cancel,
                                            contentDescription = null,
                                            tint = if (chosenOption.rating == "EXCELENTE") Color.White else if (chosenOption.rating == "REGULAR") Color(0xFFB3B3B3) else Color(0xFF71717A),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "MANIOBRA CLINICA: ${chosenOption.rating}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (chosenOption.rating == "EXCELENTE") Color.White else if (chosenOption.rating == "REGULAR") Color(0xFFB3B3B3) else Color(0xFF71717A)
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (chosenOption.allianceChange >= 0) Color(0xFF1B4D22) else Color(0xFF5A1A1A))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "ALIANZA ${if (chosenOption.allianceChange >= 0) "+" else ""}${chosenOption.allianceChange}%",
                                                color = Color.White,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (chosenOption.resistanceChange <= 0) Color(0xFF1B4D22) else Color(0xFF5A1A1A))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "RESISTENCIA ${if (chosenOption.resistanceChange >= 0) "+" else ""}${chosenOption.resistanceChange}%",
                                                color = Color.White,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Divider(color = Color.White.copy(alpha = 0.08f))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "DICTAMEN TÉCNICO DEL SUPERVISOR CLÍNICO SENIOR:",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Gray,
                                    letterSpacing = 0.8.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = evaluationFeedback,
                                    fontSize = 10.5.sp,
                                    color = Color.LightGray,
                                    lineHeight = 15.sp
                                )
                                
                                Spacer(modifier = Modifier.height(18.dp))

                                Button(
                                    onClick = {
                                        isRoundEvaluated = false
                                        selectedOptionIndex = null
                                        currentRoundIndex += 1
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = if (currentRoundIndex < 3) "CONTINUAR A SIGUIENTE RONDA" else "VER DICTAMEN DE SESIÓN",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(40.dp))
                }
            } else {
                // SUMMARY / RESULTS
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 24.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        "DICTAMEN DE PERICIA CLÍNICA AVANZADA", 
                        fontSize = 10.sp, 
                        fontWeight = FontWeight.ExtraBold, 
                        color = Color.Gray,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val scorePericia = (totalExcelentes * 100 + totalRegulares * 50) / 3
                    val verdict = if (scorePericia >= 85) {
                        "SUPERVISOR SENIOR DE INTERVENCIONES"
                    } else if (scorePericia >= 50) {
                        "CLÍNICO ADAPTATIVO MODERADO"
                    } else {
                        "CLÍNICO REACTIVO LÍMITE (Requiere supervisión preventiva)"
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0F0F12))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(14.dp))
                            .padding(20.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = if (scorePericia >= 85) Color.White else if (scorePericia >= 50) Color(0xFFB3B3B3) else Color(0xFF71717A),
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "NIVEL DE ACERTIVIDAD: $scorePericia%",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = verdict,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = if (scorePericia >= 85) Color.White else if (scorePericia >= 50) Color(0xFFB3B3B3) else Color(0xFF71717A),
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Divider(color = Color.White.copy(alpha = 0.08f))
                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("EXCELENTES", fontSize = 8.sp, color = Color.Gray)
                                    Text("$totalExcelentes / 3", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("REGULARES", fontSize = 8.sp, color = Color.Gray)
                                    Text("$totalRegulares / 3", fontSize = 13.sp, color = Color.Yellow, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("DESACERTADAS", fontSize = 8.sp, color = Color.Gray)
                                    Text("$totalDesacertadas / 3", fontSize = 13.sp, color = Color.Red, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Divider(color = Color.White.copy(alpha = 0.08f))
                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("ALIANZA DE RAPPORT LOGRADA:", fontSize = 10.sp, color = Color.LightGray)
                                Text("$allianceLevel%", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("RESISTENCIA PACIENTE RESIDUAL:", fontSize = 10.sp, color = Color.LightGray)
                                Text("$resistanceLevel%", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        "REPORTE DIAGNÓSTICO ESTRUCTURAL DISCOGNITIVO:", 
                        fontSize = 9.sp, 
                        fontWeight = FontWeight.Bold, 
                        color = Color.LightGray,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val reportText = remember {
                        val sb = StringBuilder()
                        sb.append("====================================================\n")
                        sb.append("REPORTE TÁCTICO: RESISTENCIA Y MANIOBRAS CLÍNICAS\n")
                        sb.append("NEXUS CLINICAL CORE LAB - GABINETE EXCLUSIVO\n")
                        sb.append("====================================================\n\n")
                        sb.append("• CASO DE ENTRENAMIENTO: ${scenario.patientName}\n")
                        sb.append("• TRASTORNO / DIAGNÓSTICO: ${scenario.diagnosis}\n")
                        sb.append("• META ESENCIAL: ${scenario.keyConcept}\n\n")
                        sb.append("----------------------------------------------------\n")
                        sb.append("DESGLOSE DE ACCIONES DE REESTRUCTURACIÓN:\n")
                        roundLog.forEach { log -> sb.append("- $log\n") }
                        sb.append("----------------------------------------------------\n\n")
                        sb.append("• NIVEL DE PERICIA ESTRATÉGICA: $scorePericia%\n")
                        sb.append("• ALIANZA TERAPÉUTICA FINAL: $allianceLevel%\n")
                        sb.append("• RESISTENCIA RESIDUAL PACIENTE: $resistanceLevel%\n\n")
                        sb.append("DICTAMEN FINAL DEL SUPERVISOR:\n")
                        if (scorePericia >= 85) {
                            sb.append("Se demuestra una destreza excepcional de contrarresto clínico. Sintoniza con agilidad dialéctica, reencuadra el síntoma de forma constructiva sin defensas egoicas y domina el manejo simétrico del poder transaccional.")
                        } else if (scorePericia >= 50) {
                            sb.append("Se evidencia buen control instrumental pragmático. Sin embargo, tiende a responder de manera dogmática/cientificista ocasionalmente, restándole sintonía inmediata al rapport.")
                        } else {
                            sb.append("Alerta clínica: Sus respuestas han sido excesivamente reactivas o confrontativas directas. El empuje clínico hostil al límite e invalidación conlleva cierres instantáneos de canalización psíquica.")
                        }
                        sb.toString()
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF09090C))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .padding(16.dp)
                    ) {
                        Column {
                            Text(
                                text = reportText,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp,
                                color = Color.LightGray,
                                lineHeight = 13.sp
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(reportText))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy, 
                                    contentDescription = null, 
                                    tint = Color.Black, 
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("COPIAR INFORME DETALLADO", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            activeScenario = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF18181B), contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("VOLVER AL GABINETE GENERAL", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(40.dp))
                }
            }
        }
    }
}
