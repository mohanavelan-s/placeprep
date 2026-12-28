package com.placeprep.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placeprep.exception.AppException;
import com.placeprep.model.Resume;
import com.placeprep.model.User;
import com.placeprep.repository.ResumeRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class ResumeService {

    private final ResumeRepository resumeRepository;
    private final StorageService storageService;
    private final AiService aiService;
    private final ObjectMapper objectMapper;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private IntelligenceService intelligenceService;

    public ResumeService(
            ResumeRepository resumeRepository,
            StorageService storageService,
            AiService aiService,
            ObjectMapper objectMapper
    ) {
        this.resumeRepository = resumeRepository;
        this.storageService = storageService;
        this.aiService = aiService;
        this.objectMapper = objectMapper;
    }

    public static String cleanFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) return "resume.pdf";
        try {
            byte[] bytes = fileName.getBytes(StandardCharsets.ISO_8859_1);
            String utf8 = new String(bytes, StandardCharsets.UTF_8);
            if (!utf8.contains("\uFFFD") && !utf8.contains("â")) {
                fileName = utf8;
            }
        } catch (Exception ignored) {}

        return fileName
                .replace("â\u0080\u0099", "'")
                .replace("â\u0080\u0093", "-")
                .replace("â\u0080\u0094", "--")
                .replace("â ", "'s ")
                .replace("â", "-")
                .trim();
    }

    private String extractTextFromDocx(byte[] bytes) {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("word/document.xml".equals(entry.getName())) {
                    String xml = new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                    return xml.replaceAll("<w:tab\\s*/>", "\t")
                            .replaceAll("<w:br\\s*/>", "\n")
                            .replaceAll("</w:p>", "\n")
                            .replaceAll("</w:tr>", "\n")
                            .replaceAll("<[^>]+>", " ")
                            .replaceAll("&amp;", "&")
                            .replaceAll("&lt;", "<")
                            .replaceAll("&gt;", ">")
                            .replaceAll("&quot;", "\"")
                            .replaceAll("&apos;", "'")
                            .replaceAll("[ \\t]{2,}", " ")
                            .trim();
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private String extractText(MultipartFile file, String pastedText) {
        StringBuilder extracted = new StringBuilder();

        if (file != null && !file.isEmpty()) {
            String name = (file.getOriginalFilename() != null ? file.getOriginalFilename() : "").toLowerCase();
            String mime = (file.getContentType() != null ? file.getContentType() : "").toLowerCase();

            if (mime.contains("pdf") || name.endsWith(".pdf")) {
                try (PDDocument document = PDDocument.load(file.getInputStream())) {
                    PDFTextStripper stripper = new PDFTextStripper();
                    stripper.setSortByPosition(true);
                    String text = stripper.getText(document);
                    if (text != null && !text.isBlank()) {
                        extracted.append(text.trim());
                    }
                } catch (Exception e) {
                    System.err.println("[ResumeService] PDF extraction failed: " + e.getMessage());
                }
            } else if (name.endsWith(".docx")) {
                try {
                    String docxText = extractTextFromDocx(file.getBytes());
                    if (docxText != null && !docxText.isBlank()) {
                        extracted.append(docxText);
                    }
                } catch (Exception ignored) {}
            }

            if (extracted.length() == 0) {
                try {
                    String raw = new String(file.getBytes(), StandardCharsets.UTF_8);
                    // Filter out unprintable binary chars
                    String clean = raw.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "");
                    if (clean.length() > 20) {
                        extracted.append(clean.trim());
                    }
                } catch (Exception ignored) {}
            }
        }

        if (pastedText != null && !pastedText.isBlank()) {
            if (extracted.length() > 0) {
                extracted.append("\n\n--- User Provided Notes & Corrections ---\n").append(pastedText.trim());
            } else {
                extracted.append(pastedText.trim());
            }
        }

        return extracted.toString().trim();
    }

    private static class RoleBenchmark {
        final String label;
        final List<String> keywords;
        final List<String> highlights;

        RoleBenchmark(String label, List<String> keywords, List<String> highlights) {
            this.label = label;
            this.keywords = keywords;
            this.highlights = highlights;
        }
    }

    private static final Map<String, RoleBenchmark> ROLE_BENCHMARKS = new LinkedHashMap<>();

    static {
        ROLE_BENCHMARKS.put("sde_intern", new RoleBenchmark(
                "SDE Intern",
                List.of("data structures", "algorithms", "problem solving", "python", "java", "c++", "git", "oop", "rest api", "sql", "linux", "projects", "leetcode", "debugging"),
                List.of("SDE Intern resumes score best with solid DSA mastery, clear project ownership, and core CS fundamentals (OOP, DBMS, OS).",
                        "Clean GitHub project links and hackathon / academic execution prove practical capability.")
        ));
        ROLE_BENCHMARKS.put("software_engineer", new RoleBenchmark(
                "Software Engineer",
                List.of("data structures", "algorithms", "system design", "java", "python", "c++", "sql", "testing", "apis", "projects", "git", "microservices"),
                List.of("Software Engineering resumes score best when balancing strong projects, core CS signals, and measurable impact.",
                        "Recruiters look for architectural clarity, clean design patterns, and quantifiable results.")
        ));
        ROLE_BENCHMARKS.put("backend_engineer", new RoleBenchmark(
                "Backend Engineer",
                List.of("java", "spring boot", "node.js", "rest api", "postgresql", "sql", "redis", "docker", "testing", "microservices", "system design", "kafka"),
                List.of("Backend resumes score best when showing API design, database schemas, and measurable reliability or latency wins.",
                        "Observability, caching, and clean relational data modeling establish production readiness.")
        ));
        ROLE_BENCHMARKS.put("frontend_engineer", new RoleBenchmark(
                "Frontend Engineer",
                List.of("react", "typescript", "javascript", "html", "css", "responsive", "accessibility", "performance", "state management", "testing", "tailwind"),
                List.of("Frontend resumes score best with responsive component systems, state management, and user-facing speed improvements.",
                        "Shipped web apps, clean animations, and accessibility signals attract recruiters.")
        ));
        ROLE_BENCHMARKS.put("full_stack_engineer", new RoleBenchmark(
                "Full Stack Engineer",
                List.of("react", "node.js", "sql", "api", "database", "authentication", "deployment", "testing", "typescript", "docker"),
                List.of("Full-Stack resumes score best when showing end-to-end delivery across UI, API, data, and deployment.",
                        "Evidence of shipping complete production workflows demonstrates full lifecycle autonomy.")
        ));
        ROLE_BENCHMARKS.put("data_engineer", new RoleBenchmark(
                "Data Engineer",
                List.of("sql", "etl", "elt", "data warehouse", "spark", "airflow", "python", "pipelines", "data modeling", "orchestration", "kafka", "bigquery"),
                List.of("Data Engineer resumes score best when showing pipeline ownership, warehousing, data modeling, and reliability.",
                        "Throughput, latency, freshness, and failure-recovery metrics add essential credibility.")
        ));
        ROLE_BENCHMARKS.put("data_analyst", new RoleBenchmark(
                "Data Analyst",
                List.of("sql", "excel", "power bi", "tableau", "python", "pandas", "dashboard", "kpi", "analysis", "statistics"),
                List.of("Data Analyst resumes score best with SQL, dashboards, metrics, and stakeholder-ready insight delivery.",
                        "Bullets should directly link analytical work to business decision impact and KPI growth.")
        ));
        ROLE_BENCHMARKS.put("data_scientist", new RoleBenchmark(
                "Data Scientist",
                List.of("python", "machine learning", "statistics", "pandas", "numpy", "model", "classification", "regression", "evaluation", "deep learning", "scikit-learn", "sql"),
                List.of("Data Science resumes score best with statistical rigour, model evaluation metrics, and clear problem formulation.",
                        "Demonstrating end-to-end model training, validation, and serving validates applied expertise.")
        ));
        ROLE_BENCHMARKS.put("ai_engineer", new RoleBenchmark(
                "AI Engineer",
                List.of("python", "machine learning", "deep learning", "pytorch", "tensorflow", "llm", "rag", "transformers", "embeddings", "vector", "nlp", "fine-tuning", "evaluation", "fastapi", "docker"),
                List.of("AI Engineer resumes score best when demonstrating deployed ML/LLM systems with measurable accuracy, latency, and evaluation metrics.",
                        "Pair model architecture knowledge with production serving (APIs, containers, monitoring, and cost/latency trade-offs).")
        ));
        ROLE_BENCHMARKS.put("devops_engineer", new RoleBenchmark(
                "DevOps / Cloud Engineer",
                List.of("docker", "kubernetes", "ci/cd", "terraform", "aws", "azure", "gcp", "linux", "prometheus", "grafana", "github actions", "networking", "security", "automation"),
                List.of("DevOps/Cloud resumes score best with Infrastructure as Code, CI/CD automation, reliability metrics, and observability proof.",
                        "Quantify deployment frequency, build-time savings, uptime SLOs, or cloud cost reductions.")
        ));
        ROLE_BENCHMARKS.put("mobile_engineer", new RoleBenchmark(
                "Mobile Engineer",
                List.of("kotlin", "jetpack compose", "android", "swift", "react native", "flutter", "rest api", "coroutines", "firebase", "testing", "performance", "play store"),
                List.of("Mobile resumes score best when showcasing shipped apps, smooth frame-rate/battery polish, offline caching, and clean architecture.",
                        "Highlight crash-free rates, startup time gains, or published app releases.")
        ));
        ROLE_BENCHMARKS.put("security_engineer", new RoleBenchmark(
                "Security Engineer",
                List.of("oauth", "owasp", "xss", "sql injection", "tls", "jwt", "pkce", "iam", "threat modeling", "penetration testing", "siem", "encryption", "linux"),
                List.of("Security resumes score best with concrete vulnerability findings, remediations, secure architecture work, and IAM/auth implementations.",
                        "Quantify risk reductions, audit coverage, or automated SAST/DAST guardrails.")
        ));
    }

    private RoleBenchmark getBenchmark(String targetRole) {
        if (targetRole == null || targetRole.isBlank()) {
            return ROLE_BENCHMARKS.get("software_engineer");
        }
        String norm = targetRole.trim().toLowerCase();
        if (norm.contains("intern") || norm.contains("sde intern") || norm.contains("swe intern")) return ROLE_BENCHMARKS.get("sde_intern");
        if (norm.contains("ai eng") || norm.contains("ml eng") || norm.contains("llm") || norm.contains("genai") || norm.contains("machine learning eng")) return ROLE_BENCHMARKS.get("ai_engineer");
        if (norm.contains("data eng")) return ROLE_BENCHMARKS.get("data_engineer");
        if (norm.contains("data analy") || norm.contains("business analy")) return ROLE_BENCHMARKS.get("data_analyst");
        if (norm.contains("data sci") || norm.contains("machine learn") || norm.contains("ml")) return ROLE_BENCHMARKS.get("data_scientist");
        if (norm.contains("devops") || norm.contains("sre") || norm.contains("cloud") || norm.contains("infra")) return ROLE_BENCHMARKS.get("devops_engineer");
        if (norm.contains("security") || norm.contains("cyber") || norm.contains("appsec")) return ROLE_BENCHMARKS.get("security_engineer");
        if (norm.contains("android") || norm.contains("ios") || norm.contains("mobile") || norm.contains("flutter")) return ROLE_BENCHMARKS.get("mobile_engineer");
        if (norm.contains("front")) return ROLE_BENCHMARKS.get("frontend_engineer");
        if (norm.contains("full")) return ROLE_BENCHMARKS.get("full_stack_engineer");
        if (norm.contains("back")) return ROLE_BENCHMARKS.get("backend_engineer");
        return ROLE_BENCHMARKS.get("software_engineer");
    }

    private static final List<String> JD_TECH_VOCAB = List.of(
            "java", "python", "c++", "c#", "typescript", "javascript", "go", "rust", "kotlin", "swift", "sql", "postgresql", "mysql", "mongodb", "redis",
            "spring boot", "react", "next.js", "node.js", "express", "fastapi", "django", "flask", "graphql", "rest api", "microservices",
            "docker", "kubernetes", "terraform", "aws", "azure", "gcp", "linux", "ci/cd", "github actions", "git", "kafka", "rabbitmq",
            "pytorch", "tensorflow", "scikit-learn", "pandas", "numpy", "machine learning", "deep learning", "nlp", "llm", "rag", "transformers", "langchain",
            "embeddings", "vector database", "spark", "airflow", "etl", "data modeling", "tableau", "power bi", "excel", "statistics", "a/b testing",
            "data structures", "algorithms", "system design", "oop", "dbms", "operating systems", "computer networks", "testing", "junit", "vitest", "playwright",
            "oauth", "jwt", "pkce", "owasp", "prometheus", "grafana", "observability", "tailwind", "accessibility", "jetpack compose", "firebase"
    );

    private static boolean containsWholeTerm(String normalizedText, String term) {
        String escaped = Pattern.quote(term.toLowerCase(Locale.ROOT));
        // Allow punctuation tokens like c++, c#, node.js without broken \b boundaries
        return Pattern.compile("(?<![a-z0-9])" + escaped + "(?![a-z0-9])", Pattern.CASE_INSENSITIVE)
                .matcher(normalizedText)
                .find();
    }

    private List<String> extractJdKeywords(String jobDescription) {
        if (jobDescription == null || jobDescription.isBlank()) return List.of();
        String lower = jobDescription.toLowerCase(Locale.ROOT);
        List<String> found = new ArrayList<>();
        for (String term : JD_TECH_VOCAB) {
            if (containsWholeTerm(lower, term) && !found.contains(term)) {
                found.add(term);
            }
        }
        return found;
    }

    private Map<String, Object> runHeuristicAnalysis(String resumeText, String targetRole, String jobDescription) {
        RoleBenchmark benchmark = getBenchmark(targetRole);
        String effectiveLabel = (targetRole != null && !targetRole.isBlank()) ? targetRole.trim() : benchmark.label;
        String norm = resumeText.toLowerCase(Locale.ROOT);

        // 1. Detect Sections
        boolean hasSummary = Pattern.compile("(?i)\\b(summary|objective|profile|about me)\\b").matcher(resumeText).find();
        boolean hasEducation = Pattern.compile("(?i)\\b(education|academic|bachelor|b\\.tech|degree|university|college|gpa|cgpa)\\b").matcher(resumeText).find();
        boolean hasExperience = Pattern.compile("(?i)\\b(experience|internship|employment|work history)\\b").matcher(resumeText).find();
        boolean hasProjects = Pattern.compile("(?i)\\b(projects|academic projects|personal projects|hackathon)\\b").matcher(resumeText).find();
        boolean hasSkills = Pattern.compile("(?i)\\b(skills|technical skills|technologies|tools|languages)\\b").matcher(resumeText).find();
        boolean hasAchievements = Pattern.compile("(?i)\\b(achievements|awards|certifications|competitions|honors)\\b").matcher(resumeText).find();

        int sectionPoints = 0;
        if (hasEducation) sectionPoints += 12;
        if (hasProjects) sectionPoints += 18;
        if (hasSkills) sectionPoints += 15;
        if (hasExperience) sectionPoints += 12;
        if (hasSummary) sectionPoints += 4;
        if (hasAchievements) sectionPoints += 4;

        // 2. Role keyword matching using whole-term boundary checks
        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String kw : benchmark.keywords) {
            if (containsWholeTerm(norm, kw)) {
                matched.add(kw);
            } else {
                missing.add(kw);
            }
        }
        int roleKeywordScore = (int) Math.round(((double) matched.size() / Math.max(1, benchmark.keywords.size())) * 25.0);

        // 3. Real Job Description keyword matching (when JD provided)
        List<String> jdKeywords = extractJdKeywords(jobDescription);
        List<String> jdMatched = new ArrayList<>();
        List<String> jdMissing = new ArrayList<>();
        Integer jobMatchScore = null;
        if (!jdKeywords.isEmpty()) {
            for (String kw : jdKeywords) {
                if (containsWholeTerm(norm, kw)) {
                    jdMatched.add(kw);
                } else {
                    jdMissing.add(kw);
                }
            }
            double jdOverlap = ((double) jdMatched.size() / jdKeywords.size()) * 100.0;
            double roleOverlap = ((double) matched.size() / Math.max(1, benchmark.keywords.size())) * 100.0;
            jobMatchScore = (int) Math.round(Math.min(100.0, jdOverlap * 0.78 + roleOverlap * 0.22));
            // Merge JD terms into reported matched/missing lists (JD first for visibility)
            for (String k : jdMatched) if (!matched.contains(k)) matched.add(0, k);
            for (String k : jdMissing) if (!missing.contains(k)) missing.add(0, k);
        }

        // 4. Metric Signals (quantifiable results)
        Matcher metricMatcher = Pattern.compile("(\\d+%|\\d+\\+|₹\\s?\\d+|\\$\\s?\\d+|\\d+\\s?(ms|sec|hrs|hours|days|users|records|rows|pipelines|apis|models|rps|qps|x))", Pattern.CASE_INSENSITIVE).matcher(resumeText);
        int metricCount = 0;
        while (metricMatcher.find()) metricCount++;
        int metricScore = Math.min(10, metricCount * 3);

        // 5. Action Verbs
        Matcher verbMatcher = Pattern.compile("(?i)\\b(built|developed|designed|implemented|optimized|spearheaded|architected|engineered|created|reduced|accelerated|automated|integrated|deployed|evaluated|trained)\\b").matcher(resumeText);
        int verbCount = 0;
        while (verbMatcher.find()) verbCount++;
        int verbScore = Math.min(5, verbCount);

        // Honest 0..100 score (no artificial 35-point floor for empty/off-topic text)
        int totalScore = Math.min(100, Math.max(0, sectionPoints + roleKeywordScore + metricScore + verbScore));
        if (resumeText.trim().length() < 40) {
            totalScore = Math.min(totalScore, 15);
        }

        List<String> strengths = new ArrayList<>();
        if (hasProjects) strengths.add("Projects section provides concrete evidence of hands-on building.");
        if (hasSkills) strengths.add("Dedicated skills section helps ATS parsers index your stack accurately.");
        if (!jdMatched.isEmpty()) {
            strengths.add("Direct job-description alignment on: " + String.join(", ", jdMatched.subList(0, Math.min(5, jdMatched.size()))) + ".");
        } else if (matched.size() >= 3) {
            strengths.add("Strong alignment with core " + effectiveLabel + " terms: " + String.join(", ", matched.subList(0, Math.min(5, matched.size()))) + ".");
        }
        if (metricCount >= 2) strengths.add("Includes " + metricCount + " quantified impact signal(s) reinforcing outcomes.");
        if (hasEducation) strengths.add("Structured education section detected.");

        List<String> improvements = new ArrayList<>();
        if (!jdMissing.isEmpty()) {
            improvements.add("Address job-description gaps with real project evidence for: " + String.join(", ", jdMissing.subList(0, Math.min(5, jdMissing.size()))) + ".");
        }
        if (metricCount < 2) {
            improvements.add("Quantify at least 2 project bullets with measured outcomes (e.g., latency in ms, % accuracy/F1 gain, users served, or throughput).");
        }
        if (!missing.isEmpty()) {
            improvements.add("Add concrete " + effectiveLabel + " proof for missing role terms: " + String.join(", ", missing.subList(0, Math.min(4, missing.size()))) + ".");
        }
        if (!hasExperience) {
            improvements.add("Highlight internships, open-source contributions, or collaborative engineering experience.");
        }
        if (!hasSummary) {
            improvements.add("Add a concise 2-line summary naming your target role (" + effectiveLabel + "), core stack, and strongest shipped result.");
        }

        String summary = jdKeywords.isEmpty()
                ? String.format("Grounded rule-based ATS review for %s: matched %d/%d core role terms, %d quantified metric(s), and %d/6 standard sections.",
                effectiveLabel,
                (int) benchmark.keywords.stream().filter(k -> containsWholeTerm(norm, k)).count(),
                benchmark.keywords.size(),
                metricCount,
                (hasSummary ? 1 : 0) + (hasEducation ? 1 : 0) + (hasExperience ? 1 : 0) + (hasProjects ? 1 : 0) + (hasSkills ? 1 : 0) + (hasAchievements ? 1 : 0))
                : String.format("Grounded JD match for %s: matched %d/%d technical requirements extracted from the job description (%d%% match) with %d quantified metric(s).",
                effectiveLabel, jdMatched.size(), jdKeywords.size(), jobMatchScore, metricCount);

        Map<String, Boolean> sectionMap = new LinkedHashMap<>();
        sectionMap.put("summary", hasSummary);
        sectionMap.put("education", hasEducation);
        sectionMap.put("experience", hasExperience);
        sectionMap.put("projects", hasProjects);
        sectionMap.put("skills", hasSkills);
        sectionMap.put("achievements", hasAchievements);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("score", totalScore);
        result.put("jobMatchScore", jobMatchScore);
        result.put("summary", summary);
        result.put("strengths", strengths);
        result.put("improvements", improvements);
        result.put("matchedKeywords", matched);
        result.put("missingKeywords", missing);
        result.put("sections", sectionMap);
        result.put("benchmarkHighlights", benchmark.highlights);
        result.put("evaluationMode", "deterministic_grounded");
        return result;
    }

    private static int clampScore(Number n) {
        if (n == null) return 0;
        double d = n.doubleValue();
        if (Double.isNaN(d) || Double.isInfinite(d)) return 0;
        return (int) Math.max(0, Math.min(100, Math.round(d)));
    }

    private Map<String, Object> analyzeResumeWithAi(String resumeText, String targetRole, String jobDescription) {
        RoleBenchmark benchmark = getBenchmark(targetRole);
        String effectiveLabel = (targetRole != null && !targetRole.isBlank()) ? targetRole.trim() : benchmark.label;

        // Try LLM deep analysis first
        try {
            String systemPrompt = String.format("""
                You are PlacePrep's Senior Technical Recruiter & ATS (Applicant Tracking System) Evaluation Engine.
                Evaluate the provided candidate resume text rigorously against the target role: "%s".
                %s

                Rules:
                1. Calculate an honest, realistic ATS compatibility score (0-100) based on role suitability, section completeness, metric quantification, and technical skills.
                2. If the resume has strong projects, DSA, and modern tech, score appropriately (70-90+). If it lacks metrics or essential skills, reflect that.
                3. Never inflate scores for weak or incomplete resumes. Be factual and cite actual resume evidence.
                4. Return STRICTLY a valid JSON object with NO markdown formatting, NO backticks, NO commentary:
                {
                  "score": <integer 0-100>,
                  "jobMatchScore": <integer 0-100 or null>,
                  "summary": "<2-3 sentence executive ATS review specifically naming the target role and key strengths/gaps>",
                  "strengths": ["<strength 1 with concrete evidence>", "<strength 2>", "<strength 3>", "<strength 4>"],
                  "improvements": ["<actionable improvement 1>", "<actionable improvement 2>", "<actionable improvement 3>"],
                  "matchedKeywords": ["<matched skill 1>", "<matched skill 2>", "<matched skill 3>"],
                  "missingKeywords": ["<missing keyword 1 for %s>", "<missing keyword 2>"],
                  "sections": {
                    "summary": <boolean>,
                    "education": <boolean>,
                    "experience": <boolean>,
                    "projects": <boolean>,
                    "skills": <boolean>,
                    "achievements": <boolean>
                  }
                }
                """,
                    effectiveLabel,
                    jobDescription != null && !jobDescription.isBlank() ? "Scoring focus also incorporates this Job Description: " + jobDescription : "",
                    effectiveLabel
            );

            String userPrompt = "Resume Text:\n" + (resumeText.length() > 6000 ? resumeText.substring(0, 6000) : resumeText);
            String aiResult = aiService.completePrompt(systemPrompt, userPrompt);

            if (aiResult != null && !aiResult.isBlank()) {
                String cleanJson = aiResult.replaceAll("(?s)^```json\\s*", "").replaceAll("(?s)```\\s*$", "").trim();
                int start = cleanJson.indexOf('{');
                int end = cleanJson.lastIndexOf('}');
                if (start >= 0 && end > start) {
                    cleanJson = cleanJson.substring(start, end + 1);
                }
                Map<String, Object> parsed = objectMapper.readValue(cleanJson, new TypeReference<Map<String, Object>>() {});
                Object rawScore = parsed.get("score");
                Object rawSummary = parsed.get("summary");
                if (rawScore instanceof Number scoreNum && rawSummary instanceof String summaryStr && !summaryStr.isBlank()) {
                    parsed.put("score", clampScore(scoreNum));
                    Object rawJobMatch = parsed.get("jobMatchScore");
                    if (rawJobMatch instanceof Number jm) {
                        parsed.put("jobMatchScore", clampScore(jm));
                    } else if (jobDescription == null || jobDescription.isBlank()) {
                        parsed.put("jobMatchScore", null);
                    } else {
                        // Compute deterministic JD overlap when AI omits jobMatchScore
                        Map<String, Object> fallback = runHeuristicAnalysis(resumeText, effectiveLabel, jobDescription);
                        parsed.put("jobMatchScore", fallback.get("jobMatchScore"));
                    }
                    parsed.put("strengths", castStringList(parsed.get("strengths")));
                    parsed.put("improvements", castStringList(parsed.get("improvements")));
                    parsed.put("matchedKeywords", castStringList(parsed.get("matchedKeywords")));
                    parsed.put("missingKeywords", castStringList(parsed.get("missingKeywords")));
                    parsed.put("benchmarkHighlights", benchmark.highlights);
                    parsed.put("evaluationMode", "ai_grounded");
                    return parsed;
                }
            }
        } catch (Exception ex) {
            System.err.println("[ResumeService] AI resume evaluation failed, falling back to rule engine: " + ex.getMessage());
        }

        // High-fidelity heuristic fallback
        return runHeuristicAnalysis(resumeText, effectiveLabel, jobDescription);
    }

    public Resume uploadResume(User user, MultipartFile file, String resumeText, String targetRole, String jobDescription) {
        if ((file == null || file.isEmpty()) && (resumeText == null || resumeText.isBlank())) {
            throw new AppException("Resume file or resumeText is required.", HttpStatus.BAD_REQUEST);
        }

        String secureUrl = null;
        String publicId = null;
        String storageProvider = "local";
        String fileName = "resume-text-input";
        String mimeType = "text/plain";
        long sizeBytes = 0;

        if (file != null && !file.isEmpty()) {
            fileName = cleanFileName(file.getOriginalFilename());
            mimeType = file.getContentType() != null ? file.getContentType() : "application/pdf";
            sizeBytes = file.getSize();
            try {
                StorageService.UploadResult upload = storageService.upload(file, "resume");
                secureUrl = upload.secureUrl;
                publicId = upload.publicId;
                storageProvider = upload.storageProvider;
            } catch (IOException e) {
                throw new AppException("Failed to store resume file: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
            }
        }

        String extractedText = extractText(file, resumeText);
        if (extractedText.isBlank()) {
            extractedText = resumeText != null ? resumeText.trim() : "";
        }

        String effectiveRole = (targetRole != null && !targetRole.isBlank())
                ? targetRole.trim()
                : (user.getTargetRole() != null && !user.getTargetRole().isBlank() ? user.getTargetRole() : "SDE Intern");

        Map<String, Object> analysis = analyzeResumeWithAi(extractedText, effectiveRole, jobDescription);

        int score = analysis.get("score") instanceof Number n ? clampScore(n) : 0;
        String summary = (String) analysis.getOrDefault("summary", "Resume evaluated for technical readiness.");

        List<String> strengths = castStringList(analysis.get("strengths"));
        List<String> improvements = castStringList(analysis.get("improvements"));
        List<String> matchedKw = castStringList(analysis.get("matchedKeywords"));
        List<String> missingKw = castStringList(analysis.get("missingKeywords"));

        resumeRepository.deactivateActiveResumes(user.getId());

        Resume resume = new Resume();
        resume.setUserId(user.getId());
        resume.setFileName(fileName);
        resume.setMimeType(mimeType);
        resume.setSecureUrl(secureUrl);
        resume.setPublicId(publicId);
        resume.setStorageProvider(storageProvider);
        resume.setSizeBytes((int) sizeBytes);
        resume.setExtractedText(extractedText);
        resume.setAnalysisSummary(summary);
        resume.setScore(score);
        resume.setStrengths(strengths);
        resume.setImprovements(improvements);
        resume.setKeywords(matchedKw);
        resume.setIsActive(true);

        Map<String, Object> sections = new HashMap<>();
        if (analysis.get("sections") instanceof Map<?, ?> m) {
            for (Map.Entry<?, ?> e : m.entrySet()) {
                sections.put(String.valueOf(e.getKey()), e.getValue());
            }
        }

        Map<String, Object> meta = new HashMap<>();
        meta.put("targetRole", effectiveRole);
        meta.put("jobDescriptionFocus", jobDescription);
        meta.put("jobMatchScore", analysis.get("jobMatchScore"));
        meta.put("missingKeywords", missingKw);
        meta.put("benchmarkHighlights", analysis.get("benchmarkHighlights"));
        meta.put("evaluationMode", analysis.getOrDefault("evaluationMode", "deterministic_grounded"));
        meta.put("extraction", Map.of(
                "method", (file != null && fileName.toLowerCase().endsWith(".pdf")) ? "pdfbox" : "text",
                "extractedChars", extractedText.length()
        ));
        sections.put("_analysis", meta);
        resume.setSections(sections);

        Resume saved = resumeRepository.createResume(resume);
        if (intelligenceService != null) {
            intelligenceService.recordEvidence(
                    user.getId(),
                    "Resume ATS Clarity & Measurable Impact",
                    "resume",
                    "resume",
                    saved.getId(),
                    score >= 65.0,
                    score,
                    "medium",
                    60,
                    missingKw.isEmpty() ? null : ("Missing keywords: " + String.join(", ", missingKw.subList(0, Math.min(3, missingKw.size())))),
                    summary
            );
        }
        return saved;
    }

    @SuppressWarnings("unchecked")
    private List<String> castStringList(Object obj) {
        if (obj instanceof List<?> l) {
            List<String> res = new ArrayList<>();
            for (Object o : l) {
                if (o != null) res.add(String.valueOf(o));
            }
            return res;
        }
        return Collections.emptyList();
    }

    public Resume getLatestResume(User user) {
        return resumeRepository.getLatestResume(user.getId())
                .orElseThrow(() -> new AppException("Resume not found.", HttpStatus.NOT_FOUND));
    }

    public List<Resume> listResumes(User user) {
        return resumeRepository.listResumes(user.getId());
    }

    public Map<String, Object> scoreAgainstJobDescription(User user, String resumeText, String targetRole, String jobDescription) {
        if (resumeText == null || resumeText.isBlank()) {
            Optional<Resume> latest = resumeRepository.getLatestResume(user.getId());
            if (latest.isPresent()) {
                resumeText = latest.get().getExtractedText();
            }
        }

        if (resumeText == null || resumeText.isBlank()) {
            throw new AppException("Upload a resume or paste resume text before scoring it against a job description.", HttpStatus.BAD_REQUEST);
        }

        if (jobDescription == null || jobDescription.trim().length() < 20) {
            throw new AppException("Job description text is required (min 20 characters).", HttpStatus.BAD_REQUEST);
        }

        String effectiveRole = (targetRole != null && !targetRole.isBlank())
                ? targetRole.trim()
                : (user.getTargetRole() != null && !user.getTargetRole().isBlank() ? user.getTargetRole() : "SDE Intern");

        Map<String, Object> analysis = analyzeResumeWithAi(resumeText, effectiveRole, jobDescription);
        int jobScore = analysis.get("jobMatchScore") instanceof Number n
                ? clampScore(n)
                : (analysis.get("score") instanceof Number s ? clampScore(s) : 0);

        List<String> matched = castStringList(analysis.get("matchedKeywords"));
        List<String> missing = castStringList(analysis.get("missingKeywords"));
        List<String> improvements = castStringList(analysis.get("improvements"));
        List<String> highlights = castStringList(analysis.get("benchmarkHighlights"));

        if (intelligenceService != null) {
            intelligenceService.recordEvidence(
                    user.getId(),
                    "Resume ATS Clarity & Measurable Impact",
                    "resume",
                    "resume",
                    null,
                    jobScore >= 65,
                    jobScore,
                    "medium",
                    45,
                    missing.isEmpty() ? null : ("JD gap: " + String.join(", ", missing.subList(0, Math.min(3, missing.size())))),
                    String.valueOf(analysis.getOrDefault("summary", "JD match"))
            );
        }

        Map<String, Object> match = new LinkedHashMap<>();
        match.put("atsScore", jobScore);
        match.put("jobMatchScore", jobScore);
        match.put("summary", analysis.getOrDefault("summary", "Resume matched against target job description."));
        match.put("matchedKeywords", matched);
        match.put("matchingKeywords", matched);
        match.put("missingKeywords", missing);
        match.put("benchmarkHighlights", highlights);
        match.put("recommendations", improvements);
        match.put("tailoredSuggestions", improvements);
        return match;
    }

    public Map<String, Object> clearHistory(User user) {
        List<Resume> deleted = resumeRepository.deleteByUser(user.getId());
        return Map.of(
                "deleted", deleted.size(),
                "clearedAt", OffsetDateTime.now().toString()
        );
    }

    public Map<String, Object> deleteResume(User user, UUID id) {
        Optional<Resume> deleted = resumeRepository.deleteByIdAndUser(id, user.getId());
        return Map.of(
                "success", deleted.isPresent(),
                "deletedCount", deleted.isPresent() ? 1 : 0,
                "id", id.toString()
        );
    }

    public record ResumeDownload(
            Resource resource,
            String filename,
            String contentType,
            boolean isInline,
            long contentLength
    ) {}

    public ResumeDownload getResumeFileDownload(User user, UUID resumeId) {
        Resume resume = resumeRepository.getByIdAndUser(resumeId, user.getId())
                .orElseThrow(() -> new AppException("Resume not found or belongs to another user.", HttpStatus.NOT_FOUND));
        return buildResumeDownload(resume);
    }

    public ResumeDownload getLatestResumeFileDownload(User user) {
        Resume resume = resumeRepository.getLatestResume(user.getId())
                .orElseThrow(() -> new AppException("No resume found for current user.", HttpStatus.NOT_FOUND));
        return buildResumeDownload(resume);
    }

    private ResumeDownload buildResumeDownload(Resume resume) {
        String filename = (resume.getFileName() != null && !resume.getFileName().isBlank())
                ? resume.getFileName().trim()
                : "resume.pdf";
        String lowerName = filename.toLowerCase();

        String contentType = resume.getMimeType();
        if (contentType == null || contentType.isBlank() || "application/octet-stream".equalsIgnoreCase(contentType)) {
            if (lowerName.endsWith(".pdf")) {
                contentType = "application/pdf";
            } else if (lowerName.endsWith(".txt")) {
                contentType = "text/plain; charset=utf-8";
            } else if (lowerName.endsWith(".docx")) {
                contentType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            } else if (lowerName.endsWith(".doc")) {
                contentType = "application/msword";
            } else if (lowerName.endsWith(".png")) {
                contentType = "image/png";
            } else if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) {
                contentType = "image/jpeg";
            } else {
                contentType = "application/octet-stream";
            }
        }

        boolean isInline = contentType.startsWith("image/")
                || contentType.equals("application/pdf")
                || contentType.startsWith("text/")
                || lowerName.endsWith(".pdf")
                || lowerName.endsWith(".txt");

        // 1. Try local storage if applicable
        String secureUrl = resume.getSecureUrl();
        if (secureUrl != null && (secureUrl.startsWith("/uploads/") || "local".equalsIgnoreCase(resume.getStorageProvider()))) {
            Path path = storageService.resolveLocalPath(secureUrl);
            if (path != null && Files.exists(path)) {
                try {
                    byte[] bytes = Files.readAllBytes(path);
                    return new ResumeDownload(new ByteArrayResource(bytes), filename, contentType, isInline, bytes.length);
                } catch (IOException e) {
                    System.err.println("[ResumeService] Error reading local resume file: " + e.getMessage());
                }
            }
        }

        // 2. Try remote storage (Cloudinary or HTTP/S)
        if (secureUrl != null && (secureUrl.startsWith("http://") || secureUrl.startsWith("https://"))) {
            byte[] remoteBytes = fetchRemoteBytesWithCloudinaryFallback(secureUrl);
            if (remoteBytes != null && remoteBytes.length > 0) {
                return new ResumeDownload(new ByteArrayResource(remoteBytes), filename, contentType, isInline, remoteBytes.length);
            }
        }

        // 3. Fallback to extracted text if available
        if (resume.getExtractedText() != null && !resume.getExtractedText().isBlank()) {
            byte[] textBytes = resume.getExtractedText().getBytes(StandardCharsets.UTF_8);
            String textFilename = lowerName.endsWith(".txt") ? filename : (filename.replaceAll("\\.[^.]+$", "") + "-extracted.txt");
            return new ResumeDownload(new ByteArrayResource(textBytes), textFilename, "text/plain; charset=utf-8", true, textBytes.length);
        }

        throw new AppException("Resume file not found or is no longer accessible on storage.", HttpStatus.NOT_FOUND);
    }

    private byte[] fetchRemoteBytesWithCloudinaryFallback(String urlString) {
        byte[] bytes = tryFetchUrl(urlString);
        if (bytes != null) {
            return bytes;
        }

        // If Cloudinary URL failed, try swapping resource types (raw <-> image) in case of auto-upload categorization
        if (urlString.contains("cloudinary.com")) {
            if (urlString.contains("/image/upload/")) {
                String rawUrl = urlString.replace("/image/upload/", "/raw/upload/");
                bytes = tryFetchUrl(rawUrl);
                if (bytes != null) return bytes;
            } else if (urlString.contains("/raw/upload/")) {
                String imgUrl = urlString.replace("/raw/upload/", "/image/upload/");
                bytes = tryFetchUrl(imgUrl);
                if (bytes != null) return bytes;
            }
        }
        return null;
    }

    private byte[] tryFetchUrl(String urlString) {
        try {
            URL url = new URI(urlString).toURL();
            URLConnection conn = url.openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(20000);
            if (conn instanceof HttpURLConnection http) {
                int status = http.getResponseCode();
                if (status < 200 || status >= 300) {
                    return null;
                }
            }
            try (var in = conn.getInputStream()) {
                return in.readAllBytes();
            }
        } catch (Exception e) {
            return null;
        }
    }
}
