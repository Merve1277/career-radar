package com.careerradar.matching;

import com.careerradar.profile.CareerProfile;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class MatchEngine {
    public record Result(UUID id, String source, String title, String company, String city,
                         List<String> matching, List<String> missing, List<String> preferences,
                         List<String> differences, List<String> satisfied, List<String> failed,
                         List<String> verify, boolean relevant) {}

    private static final String[] CITIES = "Adana Adıyaman Afyonkarahisar Ağrı Amasya Ankara Antalya Artvin Aydın Balıkesir Bilecik Bingöl Bitlis Bolu Burdur Bursa Çanakkale Çankırı Çorum Denizli Diyarbakır Edirne Elazığ Erzincan Erzurum Eskişehir Gaziantep Giresun Gümüşhane Hakkâri Hatay Isparta Mersin İstanbul İzmir Kars Kastamonu Kayseri Kırklareli Kırşehir Kocaeli Konya Kütahya Malatya Manisa Kahramanmaraş Mardin Muğla Muş Nevşehir Niğde Ordu Rize Sakarya Samsun Siirt Sinop Sivas Tekirdağ Tokat Trabzon Tunceli Şanlıurfa Uşak Van Yozgat Zonguldak Aksaray Bayburt Karaman Kırıkkale Batman Şırnak Bartın Ardahan Iğdır Yalova Karabük Kilis Osmaniye Düzce".split(" ");
    private static final Map<String,String> EDUCATION = Map.of("HIGH_SCHOOL","Lise","ASSOCIATE","Ön lisans",
            "BACHELOR","Lisans","MASTER","Yüksek lisans","DOCTORATE","Doktora");
    private static final Map<String,String> SECTORS = Map.of("BANK","Bankacılık","PUBLIC","Kamu",
            "DEFENSE","Savunma sanayii","PRIVATE","Özel sektör");
    private static final Map<String,String> MODES = Map.of("REMOTE","Uzaktan","ONSITE","Ofiste","HYBRID","Hibrit");
    private static final Map<String,String> TYPES = Map.of("FULL_TIME","Tam zamanlı","PART_TIME","Yarı zamanlı","INTERNSHIP","Staj");
    private static final Map<String,String> LEVELS = Map.of("INTERN","Staj","NEW_GRAD","Yeni mezun","JUNIOR","Junior");
    private static final List<String> TECHNOLOGIES = List.of("Java","JavaScript","TypeScript","Python","C#","C++",
            ".NET","Node.js","React","Angular","Vue.js","Spring Boot","SQL","PostgreSQL","Docker","Kubernetes",
            "Go","Rust","Kotlin","Redis","Git","AWS","Azure","PHP","MySQL","Swift","Scala","Django","Terraform","Kafka","MongoDB","Linux","React Native","GraphQL");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACE = Pattern.compile("[\\s_-]+");
    private record Technology(String name, String key, Pattern pattern) {}
    private static final List<Technology> VOCABULARY = TECHNOLOGIES.stream()
            .map(name -> new Technology(name,canonical(name),token(canonical(name)))).toList();

    static String fold(String raw) {
        if (raw==null) return "";
        String lower = raw.strip().toLowerCase(Locale.forLanguageTag("tr")).replace('ı','i');
        return SPACE.matcher(MARKS.matcher(Normalizer.normalize(lower,Normalizer.Form.NFKD)).replaceAll("")).replaceAll(" ");
    }

    private static String canonical(String value) {
        return fold(value).replaceAll("\\bgolang\\b","go").replaceAll("\\b(?:node[ .]?js)\\b","nodejs")
                .replaceAll("\\breact(?:[ .]?js)?\\b","react").replaceAll("\\bvue[ .]?js\\b","vue")
                .replaceAll("\\b(js|javascript)\\b","javascript").replaceAll("\\b(ts|typescript)\\b","typescript")
                .replaceAll("\\bpostgres(ql)?\\b","postgresql").replaceAll("\\bdotnet\\b",".net")
                .replaceAll("\\bc sharp\\b","c#").replaceAll("\\bk8s\\b","kubernetes")
                .replaceAll("\\bback end\\b","backend").replaceAll("\\bfront end\\b","frontend")
                .replaceAll("\\byazilim muhendisi\\b","software engineer")
                .replaceAll("\\bgelistirici(si)?\\b","developer");
    }

    private static Pattern token(String term) {
        return Pattern.compile("(?<![\\p{L}\\d+#])"+Pattern.quote(term)+"(?![\\p{L}\\d+#])");
    }

    private static boolean contains(String text, String term) {
        return !term.isBlank() && token(term).matcher(text).find();
    }

    private static String scoreType(String raw) {
        return fold(raw).replaceFirst("^kpss *","").replace(" ","");
    }

    private static List<String> parts(String value) {
        return Arrays.stream(value.split("[,;\\n]")).map(MatchEngine::fold).filter(s -> !s.isEmpty()).toList();
    }

    private static final class Evidence {
        final List<String> yes = new ArrayList<>(), no = new ArrayList<>(), review = new ArrayList<>();
        final List<String> aligned = new ArrayList<>(), different = new ArrayList<>();
        boolean related;
        void evidence(String label) { yes.add(label); related = true; }
        void preference(boolean ok, String label) { (ok ? aligned : different).add(label); }
    }

    private void requirements(CareerProfile p, Opportunity.Rules r, Evidence e) {
        if (r==null) {
            e.review.add("Zorunlu koşulları kaynak ilandan kontrol et.");
            return;
        }
        if (r.education()!=null) {
            String level = fold(r.education());
            if (p.education().isEmpty() || EDUCATION.values().stream().noneMatch(v -> fold(v).equals(level)))
                e.review.add("Eğitim şartı · "+r.education());
            else if (fold(EDUCATION.get(p.education())).equals(level)) e.yes.add("Eğitim · "+r.education());
            else e.review.add("Eğitim düzeyleri farklı. Kabul edilen düzeyi kontrol et.");
        }
        if (r.degrees()!=null) {
            if (!p.degree().isBlank() && parts(r.degrees()).contains(fold(p.degree()))) e.evidence("Bölüm adı eşleşiyor");
            else e.review.add("Kabul edilen bölümleri ve denkliği kontrol et.");
        }
        if (r.codes()!=null) {
            var codes = parts(r.codes());
            if (!codes.isEmpty() && codes.stream().allMatch(code -> p.qualificationCodes().stream().anyMatch(c -> fold(c).equals(code))))
                e.evidence("Nitelik kodları profilde kayıtlı");
            else e.review.add("Nitelik kodlarını kılavuzdan doğrula · "+r.codes());
        }
        if (r.scoreType()!=null || r.year()!=null || r.minimum()!=null) {
            boolean sameType = !scoreType(r.scoreType()).isEmpty() && scoreType(r.scoreType()).equals(scoreType(p.kpssType()));
            boolean sameYear = r.year()!=null && r.year().toString().equals(p.kpssYear());
            if (sameType) e.yes.add("KPSS puan türü · "+r.scoreType());
            else e.review.add("KPSS puan türü eksik veya farklı.");
            if (sameYear) e.yes.add("KPSS yılı · "+r.year());
            else e.review.add("KPSS sınav yılı eksik veya farklı.");
            if (sameType && sameYear && r.minimum()!=null && !p.kpssScore().isBlank()) {
                boolean pass = new BigDecimal(p.kpssScore()).compareTo(r.minimum())>=0;
                String threshold = "KPSS · "+r.minimum().toPlainString();
                if (pass) e.evidence(threshold+" tabanı karşılanıyor");
                else e.no.add(threshold+" tabanının altında");
            } else e.review.add("KPSS taban puanı için karşılaştırılabilir bilgi yok.");
        }
        if (r.additional()) e.review.add("Ek koşulları, dil sınavlarını ve belgeleri duyurudan kontrol et.");
        if (e.yes.isEmpty() && e.no.isEmpty() && e.review.isEmpty()) e.review.add("Kayıtta karşılaştırılabilir zorunlu şart yok.");
    }

    public Result evaluate(CareerProfile p, Opportunity job) {
        var e = new Evidence();
        var matching = new ArrayList<String>();
        var missing = new ArrayList<String>();
        String title = canonical(job.title());
        String text = title+" "+canonical(job.mentions());
        var skills = new LinkedHashMap<String,String>();
        for (String skill : job.skills()) skills.putIfAbsent(canonical(skill),skill);
        for (var tech : VOCABULARY) {
            if (tech.pattern().matcher(text).find() && (!tech.key().equals("go")
                    || contains(title,"go") || contains(fold(job.mentions()),"golang")))
                skills.putIfAbsent(tech.key(),tech.name());
        }
        var known = new HashSet<String>();
        for (String skill : p.skills()) {
            String key = canonical(skill);
            known.add(key);
            if (contains(title,key) || (key.length() >= 3 && contains(text,key))) skills.putIfAbsent(key,skill);
        }
        skills.forEach((key,label) -> (known.contains(key)?matching:missing).add(label));
        if (skills.isEmpty()) e.review.add("Beceri bilgisi bulunamadı.");
        var roles = p.roles().stream().filter(role -> contains(title,canonical(role))).toList();
        if (!roles.isEmpty()) e.aligned.add("Rol · "+String.join(", ",roles));
        else if (!p.roles().isEmpty()) e.different.add("Başlıkta hedef rol ifadesi bulunamadı.");
        if (job.city()!=null && !p.cities().isEmpty()) {
            boolean match = p.cities().stream().anyMatch(code -> code.equals(job.city())
                    || fold(CITIES[Integer.parseInt(code)-1]).equals(fold(job.city())));
            e.preference(match,"Şehir · "+job.city());
        } else if (!"REMOTE".equals(job.mode())) e.review.add("Şehir veya şehir tercihi belirtilmemiş.");
        if (job.mode()!=null && !p.workModes().isEmpty()) e.preference(p.workModes().contains(job.mode()),
                "Çalışma · "+MODES.getOrDefault(job.mode(),job.mode()));
        else if (job.mode()==null) e.review.add("Çalışma biçimi belirtilmemiş.");
        if ("UNCONFIRMED".equals(job.geography())) e.review.add("Türkiye’den başvuru koşulunu doğrula.");
        if ("REMOTE".equals(job.mode()) && p.workModes().isEmpty()) e.review.add("Uzaktan çalışma tercihin belirtilmemiş.");
        String level = fold(job.level());
        if (p.experience().isBlank() || level.isBlank() || level.equals("entry level"))
            e.review.add("Deneyim düzeyi karşılaştırılamadı.");
        else {
            var levels = parts(level);
            boolean exact = levels.contains(fold(p.experience()));
            if (exact || Set.of("junior","intern","new grad","mid","mid level","senior","lead").containsAll(levels))
                e.preference(exact,"Deneyim · "+LEVELS.get(p.experience())+" / "+job.level());
            else e.review.add("Deneyim şartını doğrula · "+job.level());
        }
        if (job.employment()!=null && !p.employmentTypes().isEmpty()) {
            var types = parts(job.employment());
            var recognized = TYPES.keySet().stream().filter(k -> types.contains(fold(k)) || types.contains(fold(TYPES.get(k)))).toList();
            if (!recognized.isEmpty()) e.preference(recognized.stream().anyMatch(p.employmentTypes()::contains),
                    "İstihdam · "+String.join(", ",recognized.stream().map(TYPES::get).sorted().toList()));
            else e.review.add("İstihdam türünü doğrula.");
        }
        else if (!p.employmentTypes().isEmpty()) e.review.add("İstihdam türü belirtilmemiş.");
        if (!p.industries().isEmpty()) {
            String sector = job.industry()==null ? null : SECTORS.get(job.industry());
            if (sector==null || "PRIVATE".equals(job.industry())) e.review.add("Sektör bilgisi yetersiz.");
            else {
                boolean aligned = p.industries().stream().anyMatch(v -> fold(v).equals(fold(sector)));
                e.preference(aligned,"Sektör · "+sector);
                e.related = aligned;
            }
        }
        requirements(p,job.rules(),e);
        boolean relevant = !matching.isEmpty() || !roles.isEmpty() || e.related;
        return new Result(job.id(),job.source(),job.title(),job.company(),job.city(),matching,missing,
                e.aligned,e.different,e.yes,e.no,e.review,relevant);
    }
}
