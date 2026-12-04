package com.example.macro.service

internal object WordBattleVocabulary {
    private data class Entry(val word: String, val meanings: String, val blankPhrases: List<String>)

    private val entries = """
a little|다소|
a minority of ~|소수의 ~|a minority of ~
a spread of ~|~의 분포, ~의 범위|a spread of ~
access to ~|~에 대한 접근(성)|access to ~
accurately|정확하게|
adjust|조정하다|
adopt|~을 채택하다|
afford+to부정사|~할 여유가 있다|afford to 동사원형
aid|보조 도구|
algorithm|알고리즘|
anticipation|기대|
appeal|매력|
apply|적용되다|
approach|접근법|
approximate|근사치인|
as much as ~|~만큼이나|as much as ~
assert|~을 주장하다|
atmosphere|느낌, 분위기|
attractiveness|매력|
automatically|자동적으로|
be bad at ~|~을 잘 못하다|be bad at ~
be chosen for ~|~로 선택되다|be chosen for ~
be comprised of ~|~로 구성되다|be comprised of ~
be said+to부정사|~라고 일컬어지다|be said to 동사원형
being|존재|
bi-directionality|양방향성|
break free from ~|~에서 벗어나다|break free from ~
breakthrough|획기적인 발견|
building block|구성 요소|
capability|능력|
care about ~|~에 관심을 가지다|care about ~
central|가장 중요한, 핵심적인|
challenge|어려움|
characteristic|고유한, 특유의, 특징적인|
chew|씹다|
circumstance|상황|
close|자세한, 면밀한|
cognition|인지|
come from ~|~에서 오다|come from ~
commonly|흔히|
complain|불평하다|
confused|혼란스러운|
confusion|혼란|
connect|연결되다|
connection|관계, 연관성|
constraint|제한|
content|함유량, 함량|
continent|대륙|
continue|계속 ~하다|
convince|~을 확신시키다|
countless|수많은|
creature|생명체|
cultural|문화의, 문화적인|
dataset|데이터 세트|
date back to ~|~로 거슬러 올라가다|date back to ~
defend|방어하다|
degrade|~의 질을 떨어뜨리다, ~을 악화시키다|
deliberate|의도적인, 고의적인|
depict A as B|A를 B로 묘사하다|depict A as B
derivative|모방적인|
deserve|~을 받을 만하다|
desirable|가치 있는, 선호하는|
determine|밝히다|
directly|직접적으로|
discourage|~을 방해하다|
discrimination|식별력|
displacement|퇴거|
division|부서|
eagerly|열심히, 열렬히|
ease|편의성|
echo|메아리치다, 울리다|
ecosystem|생태계|
empire|제국|
endurance|지속|
ensure|~을 확실하게 하다|
entire|전체의|
environmental|환경적인|
ethnic|소수민족의|
exclusion|제외, 배제|
existing|기존의|
fashion|유행|
fashionable|유행하는|
finish line|결승선|
finished with ~|~을 끝마친|finished with ~
fist|주먹|
flood in|몰려들다|flood in
flourish|번영하다|
foreign|낯선|
foundation|토대, 기반, 설립|
fusion|융합|
generation|생성|
genuine|진정한|
given|주어진|
goods|상품|
greens|푸른색 채소|
head start|앞선 출발|
hold that+완전한 절|~라고 생각하다|hold that +완전한 절
household|가정|
housing|주거|
identical|동일한|
identify|~을 식별하다|
illusory|착각을 일으키게 하는, 가공의|
imitation|모방|
immigrant|이민자|
in this way|이런 식으로|in this way
in turn|결국|in turn
incoming|유입되는, 들어오는|
indefinitely|무기한으로|
individual|개인, 개별의|
influence|~에 영향을 미치다|
infrastructure|사회 기반 시설|
inhibit|~을 방해하다|
injustice|불평등|
inspection|검사, 조사|
inspiration|영감|
iron|철분|
irrelevant|무관한|
it feels like ~|~한 것처럼 느껴진다|it feels like ~
Just as ~, (so) …|~하는 것처럼, …하다|Just as ~, (so) …
justice|정의|
lawyer|법률가|
lay|~을 놓다|
lazily|게으르게, 성의 없이|
leafy|잎이 무성한|
legendary|전설적인|
lesser|열등한|
lever|(기계) 레버|
likeness|유사성|
literally|말 그대로|
logical|논리적인|
low-income|저소득의|
markedly|두드러지게|
matter|중요하다|
melting pot|용광로|
merely|단지|
merit|장점, 공로|
messy|골치 아픈|
miscalculation|계산 착오|
motivating|동기를 부여하는|
multiple|많은|
multisensory|다중 감각의|
myth|잘못된 통념|
neighbourhood|지역|
nondiscrimination|무차별, 비차별|
novel|새로운|
numerous|수많은|
open|비어 있는|
openness|개방성, 개방적 태도|
ordinary|평범한|
original|원래의|
originality|독창성|
originate from ~|~에서 비롯되다|originate from ~
out of ~|~ 중(에서)|out of ~
outdated|구식의|
paradox|역설|
partner with ~|~와 협력하다|partner with ~
passionate|열정적인|
pathway|경로|
permanent|영구적인|
persuade A into+동명사|~하도록 A를 설득하다|persuade A into 동명사
physiologist|생리학자|
picture A as B|A를 B로 상상하다|picture A as B
precise|정확한|
precision|정확성|
preexisting|이미 존재하는|
principle|원리|
privilege|특권|
produce|(결과를) 낳다|
pull ~ apart|~을 분리하다, ~을 갈라놓다|pull ~ apart
push the boundaries (of ~)|경계를 확장하다|push the boundaries of ~
range|범위, 폭|
rank|~의 순위를 매기다|
rapid|급격한|
rate|속도|
rational|합리적인|
recognize|인식하다|
refer to A as B|A를 B라고 일컫다|refer to A as B
refine|~을 연마하다|
regeneration|재생|
relevant|관련이 있는|
remarkable|놀랄 만한|
rent|임대료|
resident|거주자|
response|반응|
result in ~|(결국) ~을 야기하다|result in ~
reveal|보여 주다|
seek|추구하다|
sensory|감각적인|
separately|개별적으로|
setback|좌절|
shape|형성하다|
signal|신호|
slot|칸, 구멍|
sort of|어느 정도, 다소|sort of
species|종(種)|
spinach|시금치|
straight|똑바로|
strictly speaking|엄밀히 말하면|
stuff|물건|
superhuman|초인적인|
supposed|~라고 여겨진, 소위 ~라는|
swiftly|빠르게|
take (a) hold|확실히 자리를 잡다|
take ~ for granted|~을 당연시하다|take ~ for granted
tale|이야기|
technical|전문적인|
tell A from B|A와 B를 구별하다|tell A from B
test|실험하다, 측정하다|
texture|질감|
theoretical|이론의, 이론적인|
thought|사고|
throne|왕위, 왕좌|
to one's advantage|~에게 이익이 되도록|to one's advantage
trap|~을 가두다|
trial and error|시행착오|
ultimately|궁극적으로|
up to ~|~까지|up to ~
urban|도시의|
use|용도|
virtue|미덕, 덕목|
vivid|생생한|
wellbeing|복지|
well-known|잘 알려진|
whale|고래|
willingness|의지|
""".trimIndent().lineSequence().map { line ->
        val parts = line.split('|', limit = 3)
        require(parts.size == 3 && parts[0].isNotBlank() && parts[1].isNotBlank())
        Entry(parts[0], parts[1], parts[2].takeIf(String::isNotBlank)?.split(';').orEmpty())
    }.toList()

    private val meaningsByExpression = entries.groupBy(
        keySelector = { expressionKey(it.word) },
        valueTransform = { it.meanings },
    )

    val size: Int
        get() = entries.size

    fun meanings(question: String): List<String> =
        meaningsByExpression[expressionKey(question)].orEmpty()

    fun phrasesForHint(hint: String): List<String> {
        val target = normalizeHint(hint)
        if (target.isEmpty()) return emptyList()
        return entries.filter { entry ->
            entry.meanings.split(Regex("[,;\\n/]")).any { normalizeHint(it) == target } ||
                normalizeHint(entry.meanings) == target
        }.flatMap { it.blankPhrases }
    }

    private fun expressionKey(text: String): String =
        QuizScreenParser.normalizedExpression(text.substringBefore('+').trim())

    private fun normalizeHint(text: String): String =
        text.replace("~", "").replace(Regex("[\\s,;]+"), "").trim()
}
