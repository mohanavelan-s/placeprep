package com.placeprep;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placeprep.model.CodingSubmission;
import com.placeprep.model.User;
import com.placeprep.repository.CodingSubmissionRepository;
import com.placeprep.repository.UserRepository;
import com.placeprep.security.JwtTokenProvider;
import com.placeprep.service.CodingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.*;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class CodingLabLanguagesTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CodingService codingService;

    @Autowired
    private CodingSubmissionRepository submissionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private User testUser;
    private String jwtToken;

    @BeforeEach
    void setup() {
        testUser = userRepository.findByEmail("coding_lab_tester@placeprep.test").orElseGet(() -> {
            User u = new User();
            u.setName("Coding Lab Tester");
            u.setUsername("coding_lab_tester");
            u.setEmail("coding_lab_tester@placeprep.test");
            u.setPasswordHash("$2a$10$abcdefghijklmnopqrstuvwxyz1234567890");
            u.setRole("user");
            return userRepository.createUser(u);
        });

        jwtToken = jwtTokenProvider.generateToken(testUser);
    }

    @Test
    void testSupportedLanguagesListContainsAllAdvertisedLanguages() {
        List<Map<String, Object>> languages = codingService.listLanguages();
        assertNotNull(languages);
        assertFalse(languages.isEmpty());

        List<String> keys = languages.stream()
                .map(l -> String.valueOf(l.get("key")))
                .toList();

        // Check each of the 9 advertised languages individually
        assertTrue(keys.contains("python"), "Must support Python");
        assertTrue(keys.contains("java"), "Must support Java");
        assertTrue(keys.contains("cpp"), "Must support C++");
        assertTrue(keys.contains("c"), "Must support C");
        assertTrue(keys.contains("javascript"), "Must support JavaScript");
        assertTrue(keys.contains("typescript"), "Must support TypeScript");
        assertTrue(keys.contains("go"), "Must support Go");
        assertTrue(keys.contains("rust"), "Must support Rust");
        assertTrue(keys.contains("mysql"), "Must support MySQL");
    }

    @Test
    void testStarterCodeTemplatesAvailableForAllLanguages() {
        Map<String, Object> problem = codingService.resolveProblem(Map.of("slug", "two-sum"));
        assertNotNull(problem);

        Map<String, String> starters = (Map<String, String>) problem.get("starterCode");
        assertNotNull(starters);

        List<String> advertised = List.of("python", "java", "cpp", "c", "javascript", "typescript", "go", "rust", "mysql");
        for (String lang : advertised) {
            assertTrue(starters.containsKey(lang), "Starter template missing for language: " + lang);
            assertFalse(starters.get(lang).isBlank(), "Starter code must not be empty for language: " + lang);
        }
    }

    @Test
    void testPythonExecutionAndComplexityEvaluation() {
        // 1. Efficient two-pointer solution
        String optimalPython = """
                class Solution:
                    def twoSum(self, nums, target):
                        seen = {}
                        for i, num in enumerate(nums):
                            diff = target - num
                            if diff in seen:
                                return [seen[diff], i]
                            seen[num] = i
                        return []
                """;

        Map<String, Object> reqOptimal = Map.of(
                "slug", "two-sum",
                "language", "python",
                "sourceCode", optimalPython
        );

        Map<String, Object> runOptimal = codingService.createRun(testUser, reqOptimal);
        assertEquals("analysis_only", runOptimal.get("status"));
        assertEquals(false, runOptimal.get("isSandboxExecuted"));
        Map<String, Object> rubricOpt = (Map<String, Object>) runOptimal.get("rubric");
        assertEquals("O(N)", rubricOpt.get("detectedTimeComplexity"));
        assertTrue((int) rubricOpt.get("efficiencyScore") >= 80);

        // 2. Inefficient quadratic solution
        String quadraticPython = """
                class Solution:
                    def twoSum(self, nums, target):
                        for i in range(len(nums)):
                            for j in range(i + 1, len(nums)):
                                if nums[i] + nums[j] == target:
                                    return [i, j]
                        return []
                """;

        Map<String, Object> reqQuad = Map.of(
                "slug", "two-sum",
                "language", "python",
                "sourceCode", quadraticPython
        );

        Map<String, Object> runQuad = codingService.createRun(testUser, reqQuad);
        Map<String, Object> rubricQuad = (Map<String, Object>) runQuad.get("rubric");
        assertEquals("O(N^2)", rubricQuad.get("detectedTimeComplexity"));
        assertTrue((int) rubricQuad.get("efficiencyScore") < (int) rubricOpt.get("efficiencyScore"), "Quadratic efficiency score must be lower than optimal");
    }

    @Test
    void testJavaExecutionAndBinarySearchParadigm() {
        String javaCode = """
                class Solution {
                    public int search(int[] nums, int target) {
                        int low = 0, high = nums.length - 1;
                        while (low <= high) {
                            int mid = low + (high - low) / 2;
                            if (nums[mid] == target) return mid;
                            else if (nums[mid] < target) low = mid + 1;
                            else high = mid - 1;
                        }
                        return -1;
                    }
                }
                """;

        Map<String, Object> req = Map.of(
                "slug", "binary-search",
                "language", "java",
                "sourceCode", javaCode
        );

        Map<String, Object> run = codingService.createRun(testUser, req);
        assertEquals("analysis_only", run.get("status"));
        Map<String, Object> rubric = (Map<String, Object>) run.get("rubric");
        assertEquals("O(log N)", rubric.get("detectedTimeComplexity"));
        List<String> paradigms = (List<String>) rubric.get("paradigms");
        assertTrue(paradigms.stream().anyMatch(p -> p.contains("Binary Search")));
    }

    @Test
    void testCppExecutionAndSlidingWindowParadigm() {
        String cppCode = """
                #include <vector>
                using namespace std;
                class Solution {
                public:
                    int minSubArrayLen(int target, vector<int>& nums) {
                        int left = 0, sum = 0, minLen = 1e9;
                        for (int right = 0; right < nums.size(); right++) {
                            sum += nums[right];
                            while (sum >= target) {
                                minLen = min(minLen, right - left + 1);
                                sum -= nums[left++];
                            }
                        }
                        return minLen == 1e9 ? 0 : minLen;
                    }
                };
                """;

        Map<String, Object> req = Map.of(
                "slug", "minimum-size-subarray-sum",
                "language", "cpp",
                "sourceCode", cppCode
        );

        Map<String, Object> run = codingService.createRun(testUser, req);
        Map<String, Object> rubric = (Map<String, Object>) run.get("rubric");
        List<String> paradigms = (List<String>) rubric.get("paradigms");
        assertTrue(paradigms.stream().anyMatch(p -> p.contains("Sliding Window")));
    }

    @Test
    void testJavaScriptAndTypeScriptExecution() {
        String jsCode = """
                function maxSubArray(nums) {
                    let memo = new Array(nums.length);
                    memo[0] = nums[0];
                    let maxSoFar = nums[0];
                    for (let i = 1; i < nums.length; i++) {
                        memo[i] = Math.max(nums[i], memo[i - 1] + nums[i]);
                        maxSoFar = Math.max(maxSoFar, memo[i]);
                    }
                    return maxSoFar;
                }
                """;

        Map<String, Object> reqJs = Map.of(
                "slug", "maximum-subarray",
                "language", "javascript",
                "sourceCode", jsCode
        );
        Map<String, Object> runJs = codingService.createRun(testUser, reqJs);
        assertEquals("analysis_only", runJs.get("status"));

        String tsCode = """
                function dailyTemperatures(temperatures: number[]): number[] {
                    const stack: number[] = [];
                    const res: number[] = new Array(temperatures.length).fill(0);
                    for (let i = 0; i < temperatures.length; i++) {
                        while (stack.length > 0 && temperatures[i] > temperatures[stack[stack.length - 1]]) {
                            const prev = stack.pop()!;
                            res[prev] = i - prev;
                        }
                        stack.push(i);
                    }
                    return res;
                }
                """;

        Map<String, Object> reqTs = Map.of(
                "slug", "daily-temperatures",
                "language", "typescript",
                "sourceCode", tsCode
        );
        Map<String, Object> runTs = codingService.createRun(testUser, reqTs);
        assertEquals("analysis_only", runTs.get("status"));
        Map<String, Object> rubricTs = (Map<String, Object>) runTs.get("rubric");
        List<String> paradigmsTs = (List<String>) rubricTs.get("paradigms");
        assertTrue(paradigmsTs.stream().anyMatch(p -> p.contains("Stack")));
    }

    @Test
    void testGoAndRustAndCExecution() {
        List<String> langs = List.of("go", "rust", "c");
        for (String lang : langs) {
            Map<String, Object> req = Map.of(
                    "slug", "two-sum",
                    "language", lang,
                    "sourceCode", "int solve() { return 0; }"
            );
            Map<String, Object> run = codingService.createRun(testUser, req);
            assertNotNull(run);
            assertEquals("analysis_only", run.get("status"));
            assertNotNull(run.get("rubric"));
            assertNotNull(run.get("analysis"));
        }
    }

    @Test
    void testMySqlStaticRelationalAnalysis() {
        // Valid relational query demonstrating JOIN and GROUP BY
        String sqlQuery = """
                SELECT d.name AS Department, e.name AS Employee, e.salary AS Salary
                FROM Employee e
                LEFT JOIN Department d ON e.departmentId = d.id
                WHERE e.salary IS NOT NULL
                GROUP BY d.name, e.name, e.salary;
                """;

        Map<String, Object> req = Map.of(
                "slug", "combine-two-tables",
                "language", "mysql",
                "sourceCode", sqlQuery
        );

        Map<String, Object> run = codingService.createRun(testUser, req);
        assertEquals("analysis_only", run.get("status"));

        Map<String, Object> rubric = (Map<String, Object>) run.get("rubric");
        List<String> paradigms = (List<String>) rubric.get("paradigms");
        assertTrue(paradigms.stream().anyMatch(p -> p.contains("Relational Table Join")), "Should detect JOIN");
        assertTrue(paradigms.stream().anyMatch(p -> p.contains("Group Aggregation")), "Should detect GROUP BY");

        Map<String, Object> analysis = (Map<String, Object>) run.get("analysis");
        List<String> edgeCases = (List<String>) analysis.get("edgeCasesCovered");
        assertTrue(edgeCases.stream().anyMatch(ec -> ec.contains("Null handling")), "Should detect null guarding");
    }

    @Test
    void testSubmissionPersistenceViaMockMvc() throws Exception {
        Map<String, Object> payload = Map.of(
                "slug", "two-sum",
                "language", "python",
                "sourceCode", "class Solution:\n    def twoSum(self, nums, target):\n        return [0, 1]\n",
                "stdin", "[2,7,11,15]\n9",
                "expectedOutput", "[0,1]"
        );

        mockMvc.perform(post("/api/coding/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.language").value("python"))
                .andExpect(jsonPath("$.data.status").value("analysis_only"))
                .andExpect(jsonPath("$.data.isSandboxExecuted").value(false))
                .andExpect(jsonPath("$.data.score").isNumber())
                .andExpect(jsonPath("$.data.rubric.efficiencyScore").isNumber());

        // Verify list submissions
        mockMvc.perform(get("/api/coding/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))));
    }
}
