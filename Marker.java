/*
 * Marker: the automatic marker for "Assignment: Binary Trees" (ADS101).
 *
 * 8 methods x 5 test cases x 1 mark = 40 marks. Only results are marked: there
 * are no marks for style or comments. The test cases are in the TEST CASES
 * section below and match the Marking table in the students' README.md.
 *
 * Needs a JDK (not just a JRE), version 11 or newer. Use the newest JDK you
 * have (17 or 21), so that a student who used newer Java syntax still compiles.
 *
 *     javac Marker.java
 *     java Marker student1-submission.zip     mark one submission and print its report
 *     java Marker submissions/                mark every .zip file in a folder
 *     java Marker a.zip b.zip c.zip           mark several submissions
 *
 * With more than one submission, the marker prints one line per submission and
 * writes marking-results/grades.csv plus one report per submission in
 * marking-results/reports/ (ready to send back to students).
 *
 * A submission can also be a .java file or an unzipped folder, which is handy
 * for checking the marker itself:   java Marker solution/BinaryTree.java
 *
 * What the marker does on its own:
 *   - Finds BinaryTree.java anywhere in the zip (a subfolder is fine, and the
 *     "__MACOSX" copies made by macOS are skipped). Only that file is compiled
 *     and marked.
 *   - A submission that does not compile scores 0; the report lists the errors.
 *   - It builds every test tree itself, straight from Node objects, so a bug in
 *     one method (or in the student's copy of fromLevelOrder) cannot spoil the
 *     tests of another method.
 *   - A test case earns its mark only if every check in it is right. Every
 *     method except mirror() is called twice on each tree, both answers must be
 *     right, and the tree must be unchanged afterwards.
 *   - If a method throws an exception that the README does not allow (anything
 *     but NoSuchElementException from max() on an empty tree), or calls
 *     System.exit, in any of its test cases, it scores 0 for all of them.
 *   - A test case that runs for more than TIME_LIMIT_MS (5 seconds) scores 0.
 *   - The tests run in a separate JVM, so neither System.exit nor an infinite
 *     loop in a submission can stop the marker.
 *   - A package line is ignored, and anything the student's code prints is hidden.
 */

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

public class Marker {

    // ======================================================================
    //  Settings
    // ======================================================================

    /** The class that students submit, and the file it must be in. */
    static final String CLASS_NAME = "BinaryTree";
    static final String FILE_NAME = CLASS_NAME + ".java";

    /** Each test case must finish within this many milliseconds. */
    static final long TIME_LIMIT_MS = 5000;

    /** Where the results go when several submissions are marked at once. */
    static final Path RESULTS_DIR = Paths.get("marking-results");

    // ======================================================================
    //  The eight methods that students write
    // ======================================================================

    enum Spec {
        SIZE("size", "public int size()"),
        COUNT_LEAVES("countLeaves", "public int countLeaves()"),
        HEIGHT("height", "public int height()"),
        CONTAINS("contains", "public boolean contains(int target)", int.class),
        MAX("max", "public int max()"),
        INORDER("inorder", "public List<Integer> inorder()"),
        MIRROR("mirror", "public void mirror()"),
        IS_BST("isBST", "public boolean isBST()");

        final String javaName;     // the method's name in BinaryTree.java
        final String header;       // the method header, as written in the README
        final Class<?>[] params;

        Spec(String javaName, String header, Class<?>... params) {
            this.javaName = javaName;
            this.header = header;
            this.params = params;
        }

        /** "size()" or "contains(int)": the name used in the report. */
        String title() {
            return javaName + (params.length == 0 ? "()" : "(int)");
        }
    }

    // ======================================================================
    //  TEST CASES: 5 per method, 1 mark each, in the order of the README's
    //  Marking table (if you change a description here, change it there too).
    //  A test case earns its mark only if EVERY check in it is right.
    //
    //  Trees are written in level-order notation, as in the README. The
    //  expected answers are not written here: the marker works them out with
    //  its own reference code (class Ref, near the end of this file).
    //  Random trees use fixed seeds, so every student gets the same trees.
    // ======================================================================

    static final String LEFT_CHAIN = "[6, 5, null, 4, null, 3, null, 2, null, 1]";
    static final String RIGHT_CHAIN = "[1, null, 2, null, 3, null, 4, null, 5, null, 6]";
    static final String ZIGZAG = "[1, 2, null, null, 3, 4, null, null, 5]";
    static final String PERFECT_7 = "[4, 2, 6, 1, 3, 5, 7]";
    static final String PERFECT_15 = "[8, 4, 12, 2, 6, 10, 14, 1, 3, 5, 7, 9, 11, 13, 15]";
    static final String COMPLETE_10 = "[1, 2, 3, 4, 5, 6, 7, 8, 9, 10]";
    static final String IRREGULAR_1 = "[2, 7, 5, 2, 6, null, 9, null, null, 5, 11, 4]";
    static final String IRREGULAR_2 = "[50, 30, 70, null, 40, 60, null, 35, 45, null, 65]";

    static final List<TestCase> TESTS = buildTests();
    static final int TOTAL_MARKS = TESTS.size();

    static List<TestCase> buildTests() {
        List<TestCase> t = new ArrayList<>();

        add(t, Spec.SIZE, "empty tree and a single node",
                trees("[]", "[7]"));
        add(t, Spec.SIZE, "a root with one child, and chains",
                trees("[5, 3]", "[5, null, 8]", LEFT_CHAIN, RIGHT_CHAIN));
        add(t, Spec.SIZE, "perfect and complete trees",
                trees(PERFECT_7, PERFECT_15, COMPLETE_10));
        add(t, Spec.SIZE, "irregular trees",
                trees(IRREGULAR_1, IRREGULAR_2, ZIGZAG));
        add(t, Spec.SIZE, "larger random trees",
                trees(randomTree(11, 12), randomTree(12, 16), randomTree(13, 20)));

        add(t, Spec.COUNT_LEAVES, "empty tree and a single node",
                trees("[]", "[7]"));
        add(t, Spec.COUNT_LEAVES, "nodes with only one child (chains, and chains that fork at the bottom)",
                trees("[5, 3]", "[5, null, 8]", LEFT_CHAIN, RIGHT_CHAIN, "[1, 2, null, 3, 4]", "[5, 3, 8, null, 4]"));
        add(t, Spec.COUNT_LEAVES, "perfect and complete trees",
                trees(PERFECT_7, PERFECT_15, COMPLETE_10));
        add(t, Spec.COUNT_LEAVES, "irregular trees",
                trees(IRREGULAR_1, IRREGULAR_2, ZIGZAG));
        add(t, Spec.COUNT_LEAVES, "larger random trees",
                trees(randomTree(14, 12), randomTree(15, 16), randomTree(16, 20)));

        add(t, Spec.HEIGHT, "empty tree and a single node",
                trees("[]", "[7]"));
        add(t, Spec.HEIGHT, "two nodes, and chains",
                trees("[5, 3]", "[5, null, 8]", LEFT_CHAIN, RIGHT_CHAIN));
        add(t, Spec.HEIGHT, "perfect and complete trees",
                trees(PERFECT_7, PERFECT_15, COMPLETE_10));
        add(t, Spec.HEIGHT, "unbalanced trees (the deepest leaf on the left in one, on the right in another)",
                trees("[1, 2, 3, 4, null, null, null, 5]", "[1, 2, 3, null, null, 4, 5, null, null, null, 6, 7]", ZIGZAG));
        add(t, Spec.HEIGHT, "larger random trees",
                trees(randomTree(21, 12), randomTree(22, 16), randomTree(23, 20)));

        add(t, Spec.CONTAINS, "empty tree and a single node",
                all(find("[]", 7, 0), find("[7]", 7, 8, 0)));
        add(t, Spec.CONTAINS, "targets in either subtree (the trees are not BSTs)",
                all(find("[10, 20, 5, 30, 25, 1, 7]", 30, 1, 25, 7, 10, 4, 11), find(IRREGULAR_1, 4, 11, 2, 8)));
        add(t, Spec.CONTAINS, "chains (the target at the very bottom)",
                all(find(LEFT_CHAIN, 1, 6, 0, 7), find(RIGHT_CHAIN, 6, 3, 10), find(ZIGZAG, 5, 4, 9)));
        add(t, Spec.CONTAINS, "negative values and zero",
                all(find("[0, -5, 5, -10, null, null, 10]", 0, -10, 10, -1, 1), find("[-3, -7, -1]", -7, -1, 7, 1, 0)));
        add(t, Spec.CONTAINS, "larger random trees",
                all(findSome(randomTree(31, 12)), findSome(randomTree(32, 16)), findSome(randomTree(33, 20))));

        add(t, Spec.MAX, "empty tree (must throw NoSuchElementException)",
                trees("[]"));
        add(t, Spec.MAX, "a single node, two-node trees and repeated values",
                trees("[7]", "[3, 8]", "[8, 3]", "[2, null, 6]", "[5, 5, 5]"));
        add(t, Spec.MAX, "the largest value in the left subtree or deep in the tree",
                trees("[1, 9, 2]", "[10, 5, 3, 99]", "[3, 1, 4, 1, 5, 9, 2, 6]", "[1, null, 2, null, 3, null, 50]"));
        add(t, Spec.MAX, "only negative values",
                trees("[-8]", "[-5, -10, -3, -20, -7]", "[-100, -200, -50, null, -1]"));
        add(t, Spec.MAX, "larger random trees",
                trees(randomTree(41, 12, -500, 500), randomTree(42, 16, -500, 500), randomTree(43, 20, -500, 500)));

        add(t, Spec.INORDER, "empty tree, a single node and two-node trees",
                trees("[]", "[7]", "[5, 3]", "[5, null, 8]"));
        add(t, Spec.INORDER, "perfect and complete trees",
                trees(PERFECT_7, COMPLETE_10, PERFECT_15));
        add(t, Spec.INORDER, "chains and zigzags",
                trees(LEFT_CHAIN, RIGHT_CHAIN, ZIGZAG));
        add(t, Spec.INORDER, "irregular trees with repeated and negative values",
                trees(IRREGULAR_1, "[0, -5, 5, -10, null, null, 10]", "[3, 3, -3, null, -3, 3]"));
        add(t, Spec.INORDER, "larger random trees",
                trees(randomTree(51, 12), randomTree(52, 16), randomTree(53, 20)));

        add(t, Spec.MIRROR, "empty tree, a single node and two-node trees",
                trees("[]", "[7]", "[5, 3]", "[5, null, 8]"));
        add(t, Spec.MIRROR, "perfect and complete trees",
                trees("[4, 2, 7, 1, 3, 6, 9]", COMPLETE_10, PERFECT_15));
        add(t, Spec.MIRROR, "chains and zigzags",
                trees(LEFT_CHAIN, RIGHT_CHAIN, ZIGZAG));
        add(t, Spec.MIRROR, "irregular trees",
                trees(IRREGULAR_1, IRREGULAR_2));
        add(t, Spec.MIRROR, "larger random trees",
                trees(randomTree(61, 12), randomTree(62, 16), randomTree(63, 20)));

        RefNode bst20 = randomBST(71, 20);
        add(t, Spec.IS_BST, "small trees (up to two nodes)",
                trees("[]", "[7]", "[5, 3]", "[5, null, 8]", "[5, 8]", "[5, null, 3]"));
        add(t, Spec.IS_BST, "a child on the wrong side of its parent",
                trees(PERFECT_7, "[4, 2, 6, 3, 1, 5, 7]", "[4, 6, 2, 1, 3, 5, 7]",
                        "[20, 10, 30, 5, 15, 25, 35]", "[20, 10, 30, 5, 15, 35, 25]"));
        add(t, Spec.IS_BST, "a value that is fine for its parent but wrong for a node higher up",
                trees(PERFECT_15, "[20, 10, 30, 5, 25]", "[20, 10, 30, null, null, 15, 40]",
                        "[20, 10, null, null, 15, 12, null, null, 21]", "[20, 10, null, null, 15, 12, null, null, 13]",
                        "[8, 4, 12, 2, 6, 10, 14, 1, 3, 5, 16, 9, 11, 13, 15]"));
        add(t, Spec.IS_BST, "repeated values and negative values",
                trees("[5, 3, 8, null, 5]", "[5, null, 5]", "[5, 5]",
                        "[0, -10, 10, -20, -5, 5, 20]", "[-10, -20, 0, null, null, -5, 10]"));
        add(t, Spec.IS_BST, "chains and larger trees",
                trees(RIGHT_CHAIN, LEFT_CHAIN, "[1, 2, null, 3, null, 4]",
                        bst20, swapTwoValues(bst20, 72), randomBST(73, 25)));

        return Collections.unmodifiableList(t);
    }

    static void add(List<TestCase> tests, Spec spec, String description, List<Check> checks) {
        int number = 1;
        for (TestCase other : tests) {
            if (other.spec == spec) number++;
        }
        tests.add(new TestCase(tests.size(), spec, number, description, checks));
    }

    /** One check per tree. A tree is a level-order String or a RefNode. */
    static List<Check> trees(Object... trees) {
        List<Check> checks = new ArrayList<>();
        for (Object tree : trees) checks.add(new Check(toRef(tree), null));
        return checks;
    }

    /** One check per target: contains(target) on the given tree. */
    static List<Check> find(Object tree, int... targets) {
        List<Check> checks = new ArrayList<>();
        for (int target : targets) checks.add(new Check(toRef(tree), target));
        return checks;
    }

    /** contains() on a random tree: three values that are in it, and up to three that are not. */
    static List<Check> findSome(RefNode tree) {
        List<Integer> values = Ref.levelOrderValues(tree);
        int min = Collections.min(values);
        int max = Collections.max(values);
        int gap = min;
        while (values.contains(gap)) gap++;   // the smallest missing value above min
        Set<Integer> targets = new LinkedHashSet<>(Arrays.asList(
                values.get(0), values.get(values.size() - 1), values.get(values.size() / 2), gap, max + 1, min - 1));
        return find(tree, targets.stream().mapToInt(Integer::intValue).toArray());
    }

    @SafeVarargs
    static List<Check> all(List<Check>... groups) {
        List<Check> checks = new ArrayList<>();
        for (List<Check> g : groups) checks.addAll(g);
        return checks;
    }

    static RefNode toRef(Object tree) {
        return tree instanceof RefNode ? (RefNode) tree : Ref.parse((String) tree);
    }

    static List<TestCase> testsOf(Spec spec) {
        List<TestCase> result = new ArrayList<>();
        for (TestCase t : TESTS) {
            if (t.spec == spec) result.add(t);
        }
        return result;
    }

    // ======================================================================
    //  Main
    // ======================================================================

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals(WORKER_FLAG)) {
            workerMain(args);           // internal: this is the separate JVM that runs the tests
            return;
        }
        if (args.length == 0 || args[0].startsWith("-")) {
            printUsage();
            System.exit(args.length == 0 ? 1 : 0);
        }
        List<Path> submissions = new ArrayList<>();
        for (String arg : args) {
            Path p = Paths.get(arg);
            if (!Files.exists(p)) {
                System.err.println("Not found: " + arg);
                System.exit(1);
            }
            List<Path> zips = Files.isDirectory(p) ? zipsIn(p) : Collections.<Path>emptyList();
            if (zips.isEmpty()) {
                submissions.add(p);     // a zip, a .java file, or an unzipped submission folder
            } else {
                submissions.addAll(zips);
            }
        }
        if (ToolProvider.getSystemJavaCompiler() == null) {
            System.err.println("No Java compiler found. Run the marker with a JDK (version 11 or newer), not a JRE.");
            System.exit(1);
        }
        checkWorkerJvm();
        if (submissions.size() == 1) {
            for (String line : mark(submissions.get(0)).report) System.out.println(line);
        } else {
            markMany(submissions);
        }
    }

    static void printUsage() {
        System.out.println("Usage:");
        System.out.println("  java Marker student1-submission.zip   mark one submission and print its report");
        System.out.println("  java Marker submissions/              mark every .zip file in a folder");
        System.out.println("  java Marker a.zip b.zip ...           mark several submissions");
        System.out.println();
        System.out.println("A submission can also be a BinaryTree.java file or an unzipped folder.");
        System.out.println("With several submissions, the results go to " + RESULTS_DIR + File.separator
                + " (grades.csv, and one report per submission).");
    }

    /** The .zip files directly inside a folder, in alphabetical order. */
    static List<Path> zipsIn(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(f -> Files.isRegularFile(f) && f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip"))
                    .sorted(Comparator.comparing(Path::toString))
                    .collect(Collectors.toList());
        }
    }

    /** Marks several submissions: one line each on the screen, plus grades.csv and a report per submission. */
    static void markMany(List<Path> submissions) throws IOException {
        Path reportDir = RESULTS_DIR.resolve("reports");
        Files.createDirectories(reportDir);
        Path csvFile = RESULTS_DIR.resolve("grades.csv");
        System.out.println("Marking " + submissions.size() + " submissions ...");
        int sum = 0;
        Set<String> usedIds = new HashSet<>();
        try (BufferedWriter csv = Files.newBufferedWriter(csvFile, StandardCharsets.UTF_8)) {
            List<String> header = new ArrayList<>(List.of("submission"));
            for (Spec spec : Spec.values()) header.add(spec.javaName);
            header.addAll(List.of("total", "out_of", "percent", "notes"));
            csv.write(String.join(",", header));
            csv.newLine();

            for (Path submission : submissions) {
                Result r = mark(submission);
                String id = r.id;
                for (int n = 2; !usedIds.add(id); n++) id = r.id + "-" + n;   // two submissions with the same name
                Files.write(reportDir.resolve(safeFileName(id) + ".txt"), r.report, StandardCharsets.UTF_8);
                sum += r.total();

                List<String> row = new ArrayList<>(List.of(id));
                for (Spec spec : Spec.values()) row.add(String.valueOf(r.marks.getOrDefault(spec, 0)));
                row.add(String.valueOf(r.total()));
                row.add(String.valueOf(TOTAL_MARKS));
                row.add(String.format(Locale.ROOT, "%.1f", 100.0 * r.total() / TOTAL_MARKS));
                row.add(String.join("; ", r.notes));
                csv.write(row.stream().map(Marker::csvField).collect(Collectors.joining(",")));
                csv.newLine();
                csv.flush();

                System.out.println(String.format("  %-40s %2d / %d%s", id, r.total(), TOTAL_MARKS,
                        r.notes.isEmpty() ? "" : "   " + String.join("; ", r.notes)));
            }
        }
        System.out.println();
        System.out.println(String.format(Locale.ROOT, "Done. Average: %.1f / %d", (double) sum / submissions.size(), TOTAL_MARKS));
        System.out.println("Grades:  " + csvFile);
        System.out.println("Reports: " + reportDir + File.separator);
    }

    // ======================================================================
    //  Marking one submission
    // ======================================================================

    /** Marks one submission. Never throws: every problem ends up in the report. */
    static Result mark(Path submission) {
        Result r = new Result(submissionId(submission));
        r.report.add("Assignment: Binary Trees - marking report");
        r.report.add("Submission:  " + submission);
        Path workDir = null;
        try {
            Found found = findSource(submission);
            r.report.add("Marked file: " + found.where);
            for (String note : found.notes) {
                r.report.add("Note:        " + note);
                r.notes.add(note);
            }

            workDir = Files.createTempDirectory("marker-");
            Path classDir = Files.createDirectory(workDir.resolve("classes"));
            Compiled compiled = compile(decode(found.bytes), classDir);
            if (!compiled.errors.isEmpty()) {
                r.report.add("Compiles:    NO, so the submission scores 0.");
                r.report.add("");
                r.report.add("Compiler errors:");
                for (String error : compiled.errors) r.report.add("    " + error);
                if (!compiled.classNames.isEmpty() && !compiled.classNames.contains(CLASS_NAME)) {
                    r.report.add("    (The class must be named " + CLASS_NAME + "; this file declares "
                            + String.join(", ", compiled.classNames) + ".)");
                }
                r.notes.add("does not compile");
                return finish(r);
            }
            if (!compiled.packageName.isEmpty()) {
                r.report.add("Note:        the line \"package " + compiled.packageName + ";\" was ignored");
                r.notes.add("package line ignored");
            }
            Path classFile = classDir.resolve(compiled.className.replace('.', File.separatorChar) + ".class");
            if (!Files.isRegularFile(classFile)) {
                r.report.add("Compiles:    yes, but there is no class named " + CLASS_NAME
                        + (compiled.classNames.isEmpty() ? "" : " (found: " + String.join(", ", compiled.classNames) + ")")
                        + ", so the submission scores 0.");
                r.notes.add("no class named " + CLASS_NAME);
                return finish(r);
            }
            r.report.add("Compiles:    yes");
            r.report.add("");

            RunResult run = runTests(workDir, classDir, compiled.className);
            if (run.setupProblem != null) {
                r.report.add("The marker could not test this submission: " + run.setupProblem);
                r.report.add("Every test case scores 0.");
                r.report.add("");
                r.notes.add("could not be tested: " + run.setupProblem);
                for (Spec spec : Spec.values()) r.marks.put(spec, 0);
                addSummary(r, Collections.<Spec, String>emptyMap());
            } else {
                addResults(r, run.outcomes);
            }
        } catch (Problem p) {
            r.report.add(p.getMessage());
            r.notes.add(p.note);
        } catch (Throwable e) {
            r.report.add("");
            r.report.add("MARKER ERROR: the marker could not finish this submission (" + e + ").");
            r.report.add("This is not the student's fault: mark this submission by hand.");
            r.notes.add("MARKER ERROR, mark by hand: " + oneLine(e.toString()));
        } finally {
            deleteQuietly(workDir);
        }
        return finish(r);
    }

    /** The report shows at most this many problems per test case. */
    static final int MAX_DETAILS = 3;

    /** The per-method part of the report: every test case, what went wrong, and the marks. */
    static void addResults(Result r, Map<Integer, TestOutcome> outcomes) {
        Map<Spec, String> crashes = new EnumMap<>(Spec.class);
        List<String> exited = new ArrayList<>();
        Map<String, List<String>> threw = new LinkedHashMap<>();   // exception -> the methods that threw it
        for (Spec spec : Spec.values()) {
            List<TestCase> tests = testsOf(spec);
            int passed = 0;
            String crash = null;
            Set<String> timedOut = new LinkedHashSet<>();
            boolean missing = false;
            boolean markerError = false;
            for (TestCase t : tests) {
                TestOutcome o = outcomes.get(t.index);
                if (o.passed()) passed++;
                if (crash == null) crash = o.crashName;
                if (o.timedOut) timedOut.add(String.valueOf(t.number));
                missing |= o.missing;
                markerError |= o.markerError;
            }
            int marks = crash == null ? passed : 0;
            r.marks.put(spec, marks);

            r.report.add(padRight(spec.title(), 60) + marks + " / " + tests.size());
            boolean saidMissing = false;
            for (TestCase t : tests) {
                TestOutcome o = outcomes.get(t.index);
                r.report.add(String.format("  %2d  %-7s  %s", t.number, o.status(), t.description));
                if (o.missing && saidMissing) continue;   // "method not found" once is enough
                saidMissing |= o.missing;
                List<String> details = o.details();
                for (int i = 0; i < details.size() && i < MAX_DETAILS; i++) {
                    r.report.add("               " + shorten(details.get(i), 500));
                }
                if (details.size() > MAX_DETAILS) {
                    int more = details.size() - MAX_DETAILS;
                    r.report.add("               ... and " + more + " more " + (more == 1 ? "problem" : "problems") + " in this test case");
                }
            }
            if (crash != null) {
                r.report.add("      => " + spec.title() + (crash.equals(EXIT) ? " stopped the test JVM (System.exit?)"
                        : " threw an unexpected exception (" + crash + ")")
                        + ", so it scores 0 for all " + tests.size() + " of its test cases.");
                crashes.put(spec, crash);
                if (crash.equals(EXIT)) exited.add(spec.javaName);
                else threw.computeIfAbsent(crash, k -> new ArrayList<>()).add(spec.javaName);
            }
            if (missing) r.notes.add(spec.javaName + " not found");
            if (!timedOut.isEmpty()) r.notes.add(spec.javaName + " ran out of time (test " + String.join(", ", timedOut) + ")");
            if (markerError) r.notes.add("MARKER ERROR in " + spec.javaName + ", check by hand");
            r.report.add("");
        }
        for (Map.Entry<String, List<String>> e : threw.entrySet()) {
            r.notes.add("unexpected " + e.getKey() + " in " + String.join(", ", e.getValue()));
        }
        if (!exited.isEmpty()) r.notes.add("System.exit in " + String.join(", ", exited));
        addSummary(r, crashes);
    }

    static void addSummary(Result r, Map<Spec, String> crashes) {
        r.report.add("Summary");
        for (Spec spec : Spec.values()) {
            int tests = testsOf(spec).size();
            String crash = crashes.get(spec);
            String why = crash == null ? "" : crash.equals(EXIT) ? "   stopped the test JVM (System.exit?)"
                    : "   unexpected exception (" + crash + ")";
            r.report.add(String.format("  %-16s %2d / %d%s", spec.title(), r.marks.getOrDefault(spec, 0), tests, why));
        }
    }

    static Result finish(Result r) {
        r.report.add("");
        r.report.add(String.format(Locale.ROOT, "FINAL GRADE: %d / %d (%.1f%%)",
                r.total(), TOTAL_MARKS, 100.0 * r.total() / TOTAL_MARKS));
        return r;
    }

    /** "student1-submission" for student1-submission.zip; the file or folder name otherwise. */
    static String submissionId(Path submission) {
        Path name = submission.toAbsolutePath().normalize().getFileName();
        String s = name == null ? submission.toString() : name.toString();
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".zip")) return s.substring(0, s.length() - 4);
        return s;
    }

    // ======================================================================
    //  Finding BinaryTree.java in a submission
    // ======================================================================

    static final Pattern DECLARES_CLASS = Pattern.compile("\\bclass\\s+" + CLASS_NAME + "\\b");
    static final int MAX_SOURCE_BYTES = 2_000_000;

    static Found findSource(Path submission) throws IOException, Problem {
        if (Files.isDirectory(submission)) return findInFolder(submission);
        String name = submission.getFileName().toString();
        if (name.toLowerCase(Locale.ROOT).endsWith(".java")) {
            Found f = new Found(slashes(submission), Files.readAllBytes(submission));
            if (!name.equals(FILE_NAME)) f.notes.add("the file is named " + name + "; it was marked as " + FILE_NAME);
            return f;
        }
        return findInZip(submission);   // anything else should be a zip file
    }

    static Found findInZip(Path zip) throws IOException, Problem {
        IOException firstError = null;
        for (Charset names : List.of(StandardCharsets.UTF_8, StandardCharsets.ISO_8859_1)) {   // file names in a zip: UTF-8, or an older encoding
            Map<String, byte[]> javaFiles = new TreeMap<>();
            List<String> allFiles = new ArrayList<>();
            try (ZipFile zf = new ZipFile(zip.toFile(), names)) {
                Enumeration<? extends ZipEntry> entries = zf.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry e = entries.nextElement();
                    if (e.isDirectory() || isJunk(e.getName())) continue;
                    allFiles.add(e.getName());
                    if (e.getName().toLowerCase(Locale.ROOT).endsWith(".java")) {
                        try (InputStream in = zf.getInputStream(e)) {
                            javaFiles.put(e.getName(), readAtMost(in, MAX_SOURCE_BYTES));
                        }
                    }
                }
            } catch (ZipException | IllegalArgumentException e) {
                if (firstError == null) firstError = e instanceof IOException ? (IOException) e : new IOException(e.getMessage(), e);
                continue;
            }
            return choose(javaFiles, allFiles, " (in the zip)");
        }
        String why = firstError.getMessage() != null ? firstError.getMessage() : firstError.toString();
        throw new Problem("The submission could not be opened as a zip file (" + why + "), so it scores 0.",
                "not a readable zip file");
    }

    static Found findInFolder(Path folder) throws IOException, Problem {
        Map<String, byte[]> javaFiles = new TreeMap<>();
        List<String> allFiles = new ArrayList<>();
        List<Path> paths;
        try (Stream<Path> walk = Files.walk(folder)) {
            paths = walk.filter(Files::isRegularFile).sorted().collect(Collectors.toList());
        }
        for (Path p : paths) {
            String relative = slashes(folder.relativize(p));
            if (isJunk(relative)) continue;
            allFiles.add(relative);
            if (relative.toLowerCase(Locale.ROOT).endsWith(".java")) {
                try (InputStream in = Files.newInputStream(p)) {
                    javaFiles.put(relative, readAtMost(in, MAX_SOURCE_BYTES));
                }
            }
        }
        return choose(javaFiles, allFiles, " (in " + slashes(folder) + ")");
    }

    /**
     * Picks the file to mark: one named BinaryTree.java; failing that, one named like it in another case;
     * failing that, a .java file that declares class BinaryTree. The least deeply nested one wins.
     */
    static Found choose(Map<String, byte[]> javaFiles, List<String> allFiles, String where) throws Problem {
        List<String> group = new ArrayList<>();
        String reason = null;
        for (String path : javaFiles.keySet()) {
            if (baseName(path).equals(FILE_NAME)) group.add(path);
        }
        if (group.isEmpty()) {
            for (String path : javaFiles.keySet()) {
                if (baseName(path).equalsIgnoreCase(FILE_NAME)) group.add(path);
            }
            reason = "its name is " + FILE_NAME + " in a different case";
        }
        if (group.isEmpty()) {
            for (Map.Entry<String, byte[]> e : javaFiles.entrySet()) {
                if (DECLARES_CLASS.matcher(decode(e.getValue())).find()) group.add(e.getKey());
            }
            reason = "it declares class " + CLASS_NAME;
        }
        if (group.isEmpty()) {
            String contents = allFiles.isEmpty() ? "nothing" : String.join(", ", allFiles.subList(0, Math.min(15, allFiles.size())))
                    + (allFiles.size() > 15 ? ", ... (" + allFiles.size() + " files)" : "");
            throw new Problem("No " + FILE_NAME + " was found in the submission, so it scores 0.\n"
                    + "The submission contains: " + contents, "no " + FILE_NAME + " found");
        }
        group.sort(Comparator.comparingInt((String p) -> p.split("/").length).thenComparing(Comparator.<String>naturalOrder()));
        String chosen = group.get(0);
        Found f = new Found(chosen + where, javaFiles.get(chosen));
        if (!baseName(chosen).equals(FILE_NAME)) {
            f.notes.add("there is no file named " + FILE_NAME + "; marked " + chosen + " because " + reason);
        }
        if (group.size() > 1) {
            f.notes.add(group.size() + " candidate files (" + String.join(", ", group) + "); marked " + chosen);
        }
        return f;
    }

    /** Files that are not part of the submission: macOS zip leftovers. */
    static boolean isJunk(String path) {
        for (String part : path.split("/")) {
            if (part.equals("__MACOSX") || part.startsWith("._") || part.equals(".DS_Store")) return true;
        }
        return false;
    }

    static String baseName(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    static byte[] readAtMost(InputStream in, int max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) > 0 && out.size() < max) out.write(buffer, 0, n);
        return out.toByteArray();
    }

    /** The source text. Drops the byte-order mark that some Windows editors add, and reads UTF-16 files too. */
    static String decode(byte[] bytes) {
        if (bytes.length >= 2 && ((bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xFE) || (bytes[0] == (byte) 0xFE && bytes[1] == (byte) 0xFF))) {
            return new String(bytes, StandardCharsets.UTF_16);
        }
        String s = new String(bytes, StandardCharsets.UTF_8);
        return s.startsWith("\uFEFF") ? s.substring(1) : s;
    }

    // ======================================================================
    //  Compiling (in memory, whatever the file was called)
    // ======================================================================

    static Compiled compile(String source, Path classDir) throws IOException {
        Compiled result = new Compiled();
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        JavaFileObject unit = new SimpleJavaFileObject(URI.create("string:///" + FILE_NAME), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return source;
            }
        };
        try (StandardJavaFileManager files = javac.getStandardFileManager(diagnostics, Locale.ENGLISH, StandardCharsets.UTF_8)) {
            files.setLocation(StandardLocation.CLASS_OUTPUT, List.of(classDir.toFile()));
            files.setLocation(StandardLocation.CLASS_PATH, List.of(classDir.toFile()));   // see nothing else on the disk
            JavacTask task = (JavacTask) javac.getTask(null, files, diagnostics,
                    List.of("-g", "-proc:none", "-nowarn", "-Xlint:none"), null, List.of(unit));
            try {
                for (CompilationUnitTree u : task.parse()) {
                    if (u.getPackageName() != null) result.packageName = u.getPackageName().toString();
                    for (Tree type : u.getTypeDecls()) {
                        if (type instanceof ClassTree) result.classNames.add(((ClassTree) type).getSimpleName().toString());
                    }
                }
                result.className = result.packageName.isEmpty() ? CLASS_NAME : result.packageName + "." + CLASS_NAME;
                task.generate();
            } catch (RuntimeException | Error e) {
                result.errors.add("the compiler failed: " + oneLine(e.toString()));
            }
        }
        int errorCount = 0;
        for (Diagnostic<? extends JavaFileObject> d : diagnostics.getDiagnostics()) {
            if (d.getKind() != Diagnostic.Kind.ERROR) continue;
            errorCount++;
            if (errorCount <= 10) {
                String where = d.getLineNumber() > 0 ? "line " + d.getLineNumber() + ": " : "";
                result.errors.add(where + oneLine(d.getMessage(Locale.ENGLISH)).replaceAll(" {2,}", " "));
            }
        }
        if (errorCount > 10) result.errors.add("... and " + (errorCount - 10) + " more errors");
        return result;
    }

    // ======================================================================
    //  Running the tests in a separate JVM (the marker's side)
    // ======================================================================

    static final String WORKER_FLAG = "--run-tests";   // internal: starts a test JVM
    static final String TAG = "@@marker@@ ";           // marks the test JVM's messages to the marker
    static final String EXIT = "System.exit";          // the "exception" recorded when the test JVM stops

    /** Makes sure that a test JVM can start, so that a set-up problem shows up once, not once per student. */
    static void checkWorkerJvm() {
        Path workDir = null;
        try {
            workDir = Files.createTempDirectory("marker-");
            JvmRun run = startWorker(workDir, List.of("--ping"), 60_000);
            if (run.lines.contains("READY")) return;
            System.err.println("Could not start a separate JVM to run the tests." + (run.errors.isEmpty() ? "" : " It said: " + run.errors));
        } catch (Exception e) {
            System.err.println("Could not start a separate JVM to run the tests: " + (e.getMessage() != null ? e.getMessage() : e));
        } finally {
            deleteQuietly(workDir);
        }
        System.err.println("Compile the marker with  javac Marker.java  and run it with  java Marker ...");
        System.exit(1);
    }

    /**
     * Runs every test case in a test JVM. If the test JVM stops part-way (System.exit) or a test case
     * runs out of time (an infinite loop), a new test JVM carries on with the test cases that are left.
     */
    static RunResult runTests(Path workDir, Path classDir, String className) throws Exception {
        RunResult result = new RunResult();
        List<Integer> todo = new ArrayList<>();
        for (TestCase t : TESTS) {
            result.outcomes.put(t.index, new TestOutcome());
            todo.add(t.index);
        }
        while (!todo.isEmpty()) {
            String testList = todo.stream().map(String::valueOf).collect(Collectors.joining(","));
            long timeLimit = 30_000 + todo.size() * (TIME_LIMIT_MS + 1_000);
            JvmRun run = startWorker(workDir, List.of(classDir.toString(), className, testList), timeLimit);

            boolean ready = false;
            Set<Integer> started = new HashSet<>();
            Map<Integer, String> lastCall = new HashMap<>();   // test case -> the call it was running most recently
            for (String line : run.lines) {
                String kind = firstWord(line);
                String rest = afterFirstWord(line);
                try {
                    if (kind.equals("READY")) {
                        ready = true;
                    } else if (kind.equals("SETUP")) {
                        result.setupProblem = rest;
                    } else if (kind.equals("START")) {
                        started.add(Integer.parseInt(rest));
                    } else if (kind.equals("RUNNING")) {
                        lastCall.put(Integer.parseInt(firstWord(rest)), afterFirstWord(rest));
                    } else if (kind.equals("DETAIL")) {
                        result.outcomes.get(Integer.parseInt(firstWord(rest))).add(afterFirstWord(rest));
                    } else if (kind.equals("END")) {
                        result.outcomes.get(Integer.parseInt(rest)).ended = true;
                    }
                } catch (RuntimeException e) {
                    // not one of our lines; ignore it
                }
            }
            if (result.setupProblem != null) return result;
            if (!ready) {
                throw new IllegalStateException("the test JVM did not start"
                        + (run.errors.isEmpty() ? "" : ": " + shorten(run.errors, 300)));
            }
            List<Integer> left = new ArrayList<>();
            Integer stopped = null;   // the test case that was running when the test JVM stopped
            for (int i : todo) {
                if (result.outcomes.get(i).ended) continue;
                if (stopped == null && started.contains(i)) {
                    stopped = i;
                } else {
                    left.add(i);
                }
            }
            if (stopped != null) {
                TestOutcome o = result.outcomes.get(stopped);
                String call = lastCall.containsKey(stopped) ? lastCall.get(stopped) + ": " : "";
                if (run.finished) {
                    o.crash(EXIT, call + "the test JVM stopped during this call (does the code call System.exit?)");
                } else {
                    o.timeOut(call + "did not finish within the time limit (an infinite loop?)");
                }
                o.ended = true;
            } else if (left.size() == todo.size()) {   // no progress at all: give up rather than loop forever
                throw new IllegalStateException("the test JVM stopped without finishing a test case"
                        + (run.errors.isEmpty() ? "" : ": " + shorten(run.errors, 300)));
            }
            todo = left;
        }
        return result;
    }

    /** Starts a test JVM with the given arguments and waits (at most timeLimitMs) for it to finish. */
    static JvmRun startWorker(Path workDir, List<String> args, long timeLimitMs) throws Exception {
        List<String> command = workerCommand();
        command.addAll(args);
        Path out = workDir.resolve("test-jvm-output.txt");
        Path err = workDir.resolve("test-jvm-errors.txt");
        Process process = new ProcessBuilder(command)
                .directory(workDir.toFile())       // files that the student's code writes land in the temporary folder
                .redirectOutput(out.toFile())
                .redirectError(err.toFile())
                .start();
        JvmRun run = new JvmRun();
        run.finished = process.waitFor(timeLimitMs, TimeUnit.MILLISECONDS);
        if (!run.finished) {
            process.destroyForcibly();
            process.waitFor();
        }
        for (String line : readLines(out)) {
            if (line.startsWith(TAG)) run.lines.add(line.substring(TAG.length()));
        }
        run.errors = readLines(err).stream()
                .filter(line -> !line.startsWith("Picked up "))   // JAVA_TOOL_OPTIONS notices
                .collect(Collectors.joining(" ")).trim();
        return run;
    }

    /** The command that starts a new JVM running this marker in test mode. */
    static List<String> workerCommand() throws Exception {
        String java = Paths.get(System.getProperty("java.home"), "bin", isWindows() ? "java.exe" : "java").toString();
        List<String> command = new ArrayList<>(List.of(java, "-Xmx256m"));
        CodeSource code = Marker.class.getProtectionDomain().getCodeSource();
        if (code == null || code.getLocation() == null) {   // e.g. "java Marker.java" on JDK 11
            throw new IllegalStateException("cannot tell where the marker's class files are");
        }
        Path self = Paths.get(code.getLocation().toURI());
        if (self.toString().endsWith(".java")) {
            command.add(self.toString());                // the marker was started as: java Marker.java
        } else {
            command.add("-cp");
            command.add(self.toString());                // the folder (or jar) that holds Marker.class
            command.add(Marker.class.getName());
        }
        command.add(WORKER_FLAG);
        return command;
    }

    // ======================================================================
    //  The test JVM
    // ======================================================================

    /** Each test case runs in its own thread with a large stack, so deep (but finite) recursion is fine. */
    static final long TEST_STACK_BYTES = 64L * 1024 * 1024;

    /** The test JVM: loads the student's class, runs the test cases and reports every result to the marker. */
    static void workerMain(String[] args) throws Exception {
        PrintStream toMarker = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8");
        if (args.length == 2 && args[1].equals("--ping")) {
            toMarker.println(TAG + "READY");
            Runtime.getRuntime().halt(0);
        }
        Path classDir = Paths.get(args[1]);
        String className = args[2];
        List<Integer> tests = new ArrayList<>();
        for (String s : args[3].split(",")) tests.add(Integer.parseInt(s));

        // Hide anything the student's code prints, and give it an empty System.in.
        PrintStream nowhere = new PrintStream(OutputStream.nullOutputStream());
        System.setOut(nowhere);
        System.setErr(nowhere);
        System.setIn(new ByteArrayInputStream(new byte[0]));

        Emitter out = new Emitter(toMarker);
        Student loaded;
        try {
            loaded = new Student(classDir, className);
        } catch (SetupException e) {
            out.line("SETUP " + e.getMessage());
            Runtime.getRuntime().halt(0);
            return;
        } catch (Throwable e) {
            out.line("SETUP could not load the class " + className + " (" + e + ")");
            Runtime.getRuntime().halt(0);
            return;
        }
        Student student = loaded;
        out.line("READY");

        for (int i : tests) {
            TestCase t = TESTS.get(i);
            out.line("START " + i);
            Thread thread = new Thread(null, () -> runTestCase(student, t, out), "test-" + i, TEST_STACK_BYTES);
            thread.setDaemon(true);
            thread.start();
            thread.join(TIME_LIMIT_MS);
            if (thread.isAlive()) {
                String call = out.lastCall(i);
                out.detail(i, "TIMEOUT", (call == null ? "" : call + ": ") + "did not finish within "
                        + seconds(TIME_LIMIT_MS) + " (an infinite loop?)");
                out.line("END " + i);
                Runtime.getRuntime().halt(0);   // the marker starts a new test JVM for the test cases that are left
            }
            out.line("END " + i);
        }
        out.line("DONE");
        Runtime.getRuntime().halt(0);   // stop now, even if the student's code started threads of its own
    }

    /** Runs every check of one test case, reporting each one that goes wrong. */
    static void runTestCase(Student s, TestCase t, Emitter out) {
        String missing = s.missing.get(t.spec);
        if (missing != null) {
            out.detail(t.index, "MISSING", missing);
            return;
        }
        for (Check c : t.checks) {
            String call = c.call(t.spec);
            out.running(t.index, call);
            try {
                String problem = runCheck(s, t.spec, c, call);
                if (problem != null) out.detail(t.index, "FAIL", problem);
            } catch (StudentException e) {
                Throwable thrown = e.thrown instanceof ExceptionInInitializerError && e.thrown.getCause() != null
                        ? e.thrown.getCause() : e.thrown;
                String hint = thrown instanceof NoSuchElementException
                        ? " (NoSuchElementException is allowed only from max() on an empty tree)" : "";
                out.detail(t.index, "CRASH", simpleName(thrown) + " " + call + ": "
                        + describe(thrown, s.classNames) + e.context + hint);
            } catch (VirtualMachineError e) {   // e.g. OutOfMemoryError just after the student's code ran
                out.detail(t.index, "CRASH", simpleName(e) + " " + call + ": threw " + simpleName(e));
            } catch (Throwable e) {
                out.detail(t.index, "ERROR", call + ": the marker could not run this check (" + e + ")");
            }
        }
    }

    /**
     * Runs one check on a freshly built tree. Returns null if it passes, or what went wrong.
     * Throws StudentException if the student's code throws an exception that the README does not allow.
     */
    static String runCheck(Student s, Spec spec, Check c, String call) throws StudentException {
        Object tree = s.newTree(c.tree);

        if (spec == Spec.MIRROR) {
            s.call(spec, tree);
            RefNode expected = Ref.mirror(c.tree);
            RefNode after;
            try {
                after = s.readTree(tree);
            } catch (NotATree e) {
                return call + ": afterwards the tree is broken: " + e.getMessage();
            }
            if (!Ref.same(expected, after)) {
                return call + ": expected the tree to become " + Ref.format(expected) + ", but it became " + Ref.format(after);
            }
            return null;
        }

        if (spec == Spec.MAX && c.tree == null) {   // the one case where an exception is required
            for (int k = 1; k <= 2; k++) {
                Object result;
                try {
                    result = s.call(spec, tree);
                } catch (StudentException e) {
                    if (e.thrown instanceof NoSuchElementException) continue;
                    throw e;
                }
                return call + ": expected a NoSuchElementException, but " + (k == 1 ? "it" : "the second call")
                        + " returned " + show(result);
            }
            return null;
        }

        // Every other method: call it twice; both answers must be right and the tree must not change.
        Object expected = Ref.answer(spec, c.tree, c.target);
        Object[] args = c.target == null ? new Object[0] : new Object[]{c.target};
        Object first = null;
        for (int k = 1; k <= 2; k++) {
            Object actual = copyOf(s.call(spec, tree, args));
            if (!sameAnswer(expected, actual)) {
                if (k == 1) return call + ": expected " + show(expected) + ", got " + show(actual);
                return call + ": the first call returned " + show(first) + " (right), but the second call returned "
                        + show(actual) + " (does the method keep information in a field between calls?)";
            }
            first = actual;
            String changed = s.changedTree(tree, c.tree);
            if (changed != null) {
                return call + ": returned the right answer, but changed the tree to " + changed
                        + " (only mirror() may change the tree)";
            }
        }
        return null;
    }

    /** A copy of a returned list, taken at once, so that later calls cannot change it. */
    static Object copyOf(Object result) throws StudentException {
        if (!(result instanceof List)) return result;
        try {
            return new ArrayList<Object>((List<?>) result);
        } catch (Throwable e) {
            throw new StudentException(e, " (while the marker read the list that was returned)");
        }
    }

    /** Numbers are compared by value, so a long or short result is fine too. */
    static boolean sameAnswer(Object expected, Object actual) {
        if (expected instanceof Integer) {
            return (actual instanceof Integer || actual instanceof Long || actual instanceof Short || actual instanceof Byte)
                    && ((Number) actual).longValue() == (Integer) expected;
        }
        if (expected instanceof List) {
            return actual instanceof List && expected.equals(actual);   // the same elements in the same order
        }
        return expected.equals(actual);
    }

    /** One line about an exception from the student's code: its type, the line it came from, and its message. */
    static String describe(Throwable e, Set<String> studentClasses) {
        if (e instanceof ExceptionInInitializerError && e.getCause() != null) e = e.getCause();
        StringBuilder s = new StringBuilder("threw ").append(simpleName(e));
        for (StackTraceElement frame : e.getStackTrace()) {
            if (studentClasses.contains(frame.getClassName()) && frame.getLineNumber() > 0) {
                s.append(" at line ").append(frame.getLineNumber()).append(" (in ").append(frame.getMethodName()).append(")");
                break;
            }
        }
        if (e instanceof StackOverflowError) {
            s.append(": infinite recursion? Check that every call gets closer to a base case");
        } else {
            String message;
            try {
                message = e.getMessage();
            } catch (Throwable ignored) {
                message = null;
            }
            if (message != null) s.append(": ").append(shorten(oneLine(message), 200));
        }
        return s.toString();
    }

    static String simpleName(Throwable e) {
        String name = e.getClass().getSimpleName();
        return name.isEmpty() ? e.getClass().getName() : name;
    }

    // ======================================================================
    //  The student's class, seen through reflection
    // ======================================================================

    static final String RULE_1 = "(Rule 1 in the README: the provided code must not be changed.)";

    static final class Student {
        final Class<?> treeClass;
        final Field root;
        final Field value;
        final Field left;
        final Field right;
        final Constructor<?> treeConstructor;
        final Constructor<?> nodeConstructor;
        final Map<Spec, Method> methods = new EnumMap<>(Spec.class);
        final Map<Spec, String> missing = new EnumMap<>(Spec.class);   // why a method cannot be called
        final Set<String> classNames;                                  // the student's classes (for stack traces)

        Student(Path classDir, String className) throws Exception {
            classNames = classNamesIn(classDir);
            // The parent is the platform class loader, so no other BinaryTree.class on the disk can get in the way.
            URLClassLoader loader = new URLClassLoader(new URL[]{classDir.toUri().toURL()}, ClassLoader.getPlatformClassLoader());
            treeClass = Class.forName(className, false, loader);
            root = field(treeClass, "root", null);
            Class<?> nodeClass = root.getType();
            if (nodeClass.isPrimitive() || nodeClass.getName().startsWith("java.")) {
                throw new SetupException("the root field should be a Node, but it is a " + nodeClass.getSimpleName() + ". " + RULE_1);
            }
            value = field(nodeClass, "value", null);
            if (value.getType() != int.class && value.getType() != Integer.class) {
                throw new SetupException("the value field of Node should be an int. " + RULE_1);
            }
            left = field(nodeClass, "left", nodeClass);
            right = field(nodeClass, "right", nodeClass);
            try {
                treeConstructor = treeClass.getDeclaredConstructor();
            } catch (NoSuchMethodException e) {
                throw new SetupException("BinaryTree has no constructor without parameters. " + RULE_1);
            }
            treeConstructor.setAccessible(true);
            nodeConstructor = pickNodeConstructor(nodeClass);
            for (Spec spec : Spec.values()) {
                try {
                    Method m = treeClass.getDeclaredMethod(spec.javaName, spec.params);
                    m.setAccessible(true);
                    methods.put(spec, m);
                } catch (NoSuchMethodException | LinkageError e) {
                    missing.put(spec, "method not found; it should be: " + spec.header + similarMethods(treeClass, spec.javaName));
                }
            }
        }

        static Field field(Class<?> cls, String name, Class<?> type) throws SetupException {
            try {
                Field f = cls.getDeclaredField(name);
                if (type != null && f.getType() != type) {
                    throw new SetupException("the field " + name + " in " + cls.getSimpleName() + " has the wrong type. " + RULE_1);
                }
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
                throw new SetupException("there is no field named " + name + " in " + cls.getSimpleName() + ". " + RULE_1);
            }
        }

        /** Prefers Node(int value), as in the provided code; any other constructor works too (the fields are set anyway). */
        Constructor<?> pickNodeConstructor(Class<?> nodeClass) throws SetupException {
            Constructor<?> best = null;
            int bestRank = -1;
            for (Constructor<?> c : nodeClass.getDeclaredConstructors()) {
                List<Class<?>> p = Arrays.asList(c.getParameterTypes());
                int rank = p.equals(List.of(int.class)) || p.equals(List.of(treeClass, int.class)) ? 2
                        : p.contains(int.class) ? 1 : 0;
                if (rank > bestRank) {
                    best = c;
                    bestRank = rank;
                }
            }
            if (best == null) throw new SetupException("the Node class has no constructor. " + RULE_1);
            best.setAccessible(true);
            return best;
        }

        /** Builds the student's version of a tree, node by node. */
        Object newTree(RefNode r) throws StudentException {
            Object tree = construct(treeConstructor);
            set(root, tree, newNode(r, tree));
            return tree;
        }

        Object newNode(RefNode r, Object tree) throws StudentException {
            if (r == null) return null;
            Class<?>[] types = nodeConstructor.getParameterTypes();
            Object[] args = new Object[types.length];
            for (int i = 0; i < types.length; i++) {
                if (types[i] == int.class || types[i] == Integer.class) args[i] = r.value;
                else if (types[i] == treeClass) args[i] = tree;   // Node is an inner (non-static) class
                else args[i] = defaultValue(types[i]);
            }
            Object node = construct(nodeConstructor, args);
            set(value, node, r.value);
            set(left, node, newNode(r.left, tree));
            set(right, node, newNode(r.right, tree));
            return node;
        }

        /** Reads the student's tree back into a RefNode tree, without trusting it to be a proper tree. */
        RefNode readTree(Object tree) throws NotATree {
            Set<Object> path = Collections.newSetFromMap(new IdentityHashMap<>());
            int[] budget = {10_000};
            return readNode(get(root, tree), path, budget);
        }

        RefNode readNode(Object node, Set<Object> path, int[] budget) throws NotATree {
            if (node == null) return null;
            if (!path.add(node)) throw new NotATree("it has a cycle (a node links back to a node above it)");
            if (--budget[0] < 0) throw new NotATree("it has more than 10000 nodes");
            Object v = get(value, node);
            if (v == null) throw new NotATree("a node holds null");
            RefNode copy = new RefNode(((Number) v).intValue());
            copy.left = readNode(get(left, node), path, budget);
            copy.right = readNode(get(right, node), path, budget);
            path.remove(node);
            return copy;
        }

        /** null if the tree still matches the original; otherwise what it looks like now. */
        String changedTree(Object tree, RefNode original) {
            try {
                RefNode now = readTree(tree);
                return Ref.same(original, now) ? null : Ref.format(now);
            } catch (NotATree e) {
                return "something that is not a tree (" + e.getMessage() + ")";
            }
        }

        Object call(Spec spec, Object tree, Object... args) throws StudentException {
            try {
                return methods.get(spec).invoke(tree, args);
            } catch (InvocationTargetException e) {
                throw new StudentException(e.getCause() != null ? e.getCause() : e, "");
            } catch (LinkageError e) {          // e.g. the class's static initializer failed
                throw new StudentException(e, "");
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        static Object construct(Constructor<?> c, Object... args) throws StudentException {
            try {
                return c.newInstance(args);
            } catch (InvocationTargetException e) {
                throw new StudentException(e.getCause() != null ? e.getCause() : e,
                        " (while the marker was building the test tree)");
            } catch (LinkageError e) {
                throw new StudentException(e, " (while the marker was building the test tree)");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        static void set(Field f, Object target, Object v) {
            try {
                f.set(target, v);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        static Object get(Field f, Object target) {
            try {
                return f.get(target);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        static Object defaultValue(Class<?> type) {
            if (!type.isPrimitive()) return null;
            if (type == boolean.class) return false;
            if (type == char.class) return '\0';
            if (type == byte.class) return (byte) 0;
            if (type == short.class) return (short) 0;
            if (type == long.class) return 0L;
            if (type == float.class) return 0f;
            if (type == double.class) return 0d;
            return 0;
        }

        /** The names of the classes in classDir, e.g. BinaryTree and BinaryTree$Node. */
        static Set<String> classNamesIn(Path classDir) throws IOException {
            try (Stream<Path> walk = Files.walk(classDir)) {
                return walk.filter(p -> p.toString().endsWith(".class"))
                        .map(p -> slashes(classDir.relativize(p)).replace('/', '.').replaceAll("\\.class$", ""))
                        .collect(Collectors.toSet());
            }
        }

        /** " (found: int Size())" if the class has methods with a similar name. */
        static String similarMethods(Class<?> cls, String name) {
            List<String> similar = new ArrayList<>();
            try {
                for (Method m : cls.getDeclaredMethods()) {
                    if (m.getName().equalsIgnoreCase(name)) {
                        similar.add(m.getReturnType().getSimpleName() + " " + m.getName() + "(" + Arrays.stream(m.getParameterTypes())
                                .map(Class::getSimpleName).collect(Collectors.joining(", ")) + ")");
                    }
                }
            } catch (LinkageError e) {
                // cannot list the methods; say nothing more
            }
            return similar.isEmpty() ? "" : " (found: " + String.join(", ", similar) + ")";
        }
    }

    /** What the test JVM tells the marker. Every message is one line that starts with TAG. */
    static final class Emitter {
        final PrintStream out;
        final Map<Integer, String> calls = new ConcurrentHashMap<>();

        Emitter(PrintStream out) {
            this.out = out;
        }

        void line(String text) {
            out.println(TAG + oneLine(text));
        }

        void running(int test, String call) {
            calls.put(test, call);
            line("RUNNING " + test + " " + call);
        }

        void detail(int test, String kind, String text) {
            line("DETAIL " + test + " " + kind + " " + text);
        }

        String lastCall(int test) {
            return calls.get(test);
        }
    }

    // ======================================================================
    //  Reference trees and answers
    // ======================================================================

    static final class RefNode {
        int value;
        RefNode left;
        RefNode right;

        RefNode(int value) {
            this.value = value;
        }
    }

    /** The marker's own, trusted versions of the eight methods, plus level-order notation. */
    static final class Ref {

        static Object answer(Spec spec, RefNode tree, Integer target) {
            switch (spec) {
                case SIZE: return size(tree);
                case COUNT_LEAVES: return leaves(tree);
                case HEIGHT: return height(tree);
                case CONTAINS: return contains(tree, target);
                case MAX: return max(tree);
                case INORDER: return inorder(tree);
                case IS_BST: return isBST(tree, null, null);
                default: throw new IllegalArgumentException("no single answer for " + spec);
            }
        }

        static int size(RefNode n) {
            return n == null ? 0 : 1 + size(n.left) + size(n.right);
        }

        static int leaves(RefNode n) {
            if (n == null) return 0;
            if (n.left == null && n.right == null) return 1;
            return leaves(n.left) + leaves(n.right);
        }

        static int height(RefNode n) {
            return n == null ? -1 : 1 + Math.max(height(n.left), height(n.right));
        }

        static boolean contains(RefNode n, int target) {
            return n != null && (n.value == target || contains(n.left, target) || contains(n.right, target));
        }

        static int max(RefNode n) {   // n is not null
            int m = n.value;
            if (n.left != null) m = Math.max(m, max(n.left));
            if (n.right != null) m = Math.max(m, max(n.right));
            return m;
        }

        static List<Integer> inorder(RefNode n) {
            List<Integer> result = new ArrayList<>();
            inorder(n, result);
            return result;
        }

        static void inorder(RefNode n, List<Integer> result) {
            if (n == null) return;
            inorder(n.left, result);
            result.add(n.value);
            inorder(n.right, result);
        }

        static RefNode mirror(RefNode n) {
            if (n == null) return null;
            RefNode m = new RefNode(n.value);
            m.left = mirror(n.right);
            m.right = mirror(n.left);
            return m;
        }

        static boolean isBST(RefNode n, Integer low, Integer high) {
            if (n == null) return true;
            if ((low != null && n.value <= low) || (high != null && n.value >= high)) return false;
            return isBST(n.left, low, n.value) && isBST(n.right, n.value, high);
        }

        static boolean same(RefNode a, RefNode b) {
            if (a == null || b == null) return a == b;
            return a.value == b.value && same(a.left, b.left) && same(a.right, b.right);
        }

        static RefNode copy(RefNode n) {
            if (n == null) return null;
            RefNode c = new RefNode(n.value);
            c.left = copy(n.left);
            c.right = copy(n.right);
            return c;
        }

        static RefNode insert(RefNode n, int v) {
            if (n == null) return new RefNode(v);
            if (v < n.value) n.left = insert(n.left, v);
            else n.right = insert(n.right, v);
            return n;
        }

        /** The nodes in level order. */
        static List<RefNode> nodes(RefNode root) {
            List<RefNode> result = new ArrayList<>();
            if (root == null) return result;
            ArrayDeque<RefNode> queue = new ArrayDeque<>();
            queue.add(root);
            while (!queue.isEmpty()) {
                RefNode n = queue.remove();
                result.add(n);
                if (n.left != null) queue.add(n.left);
                if (n.right != null) queue.add(n.right);
            }
            return result;
        }

        static List<Integer> levelOrderValues(RefNode root) {
            return nodes(root).stream().map(n -> n.value).collect(Collectors.toList());
        }

        /** Builds a tree from level-order notation, e.g. "[8, 3, 10, null, 6]". */
        static RefNode parse(String levelOrder) {
            String s = levelOrder.trim();
            if (!s.startsWith("[") || !s.endsWith("]")) throw new IllegalArgumentException("not a level-order list: " + levelOrder);
            s = s.substring(1, s.length() - 1).trim();
            if (s.isEmpty()) return null;
            String[] parts = s.split(",");
            Integer[] values = new Integer[parts.length];
            for (int i = 0; i < parts.length; i++) {
                String p = parts[i].trim();
                values[i] = p.equals("null") ? null : Integer.valueOf(p);
            }
            if (values[0] == null) return null;
            RefNode root = new RefNode(values[0]);
            ArrayDeque<RefNode> waiting = new ArrayDeque<>();
            waiting.add(root);
            int i = 1;
            while (i < values.length) {
                RefNode parent = waiting.remove();
                if (values[i] != null) {
                    parent.left = new RefNode(values[i]);
                    waiting.add(parent.left);
                }
                i++;
                if (i < values.length && values[i] != null) {
                    parent.right = new RefNode(values[i]);
                    waiting.add(parent.right);
                }
                i++;
            }
            return root;
        }

        /** The tree in level-order notation, exactly as BinaryTree.toString() writes it. */
        static String format(RefNode root) {
            List<String> items = new ArrayList<>();
            List<RefNode> level = new ArrayList<>();
            level.add(root);
            // A level-by-level walk that writes "null" for every missing child of a node that exists.
            while (!level.isEmpty()) {
                List<RefNode> next = new ArrayList<>();
                for (RefNode n : level) {
                    if (n == null) {
                        items.add("null");
                    } else {
                        items.add(String.valueOf(n.value));
                        next.add(n.left);
                        next.add(n.right);
                    }
                }
                level = next;
            }
            while (!items.isEmpty() && items.get(items.size() - 1).equals("null")) items.remove(items.size() - 1);
            return "[" + String.join(", ", items) + "]";
        }
    }

    /** A tree of n nodes with a random shape and random values from 1 to 99. The seed fixes the tree. */
    static RefNode randomTree(long seed, int n) {
        return randomTree(seed, n, 1, 99);
    }

    /** A tree of n nodes with a random shape and random values from lo to hi. The seed fixes the tree. */
    static RefNode randomTree(long seed, int n, int lo, int hi) {
        Random random = new Random(seed);
        RefNode root = new RefNode(lo + random.nextInt(hi - lo + 1));
        for (int i = 1; i < n; i++) {
            RefNode node = root;
            while (true) {   // walk down at random until there is a free spot
                if (random.nextBoolean()) {
                    if (node.left == null) {
                        node.left = new RefNode(lo + random.nextInt(hi - lo + 1));
                        break;
                    }
                    node = node.left;
                } else {
                    if (node.right == null) {
                        node.right = new RefNode(lo + random.nextInt(hi - lo + 1));
                        break;
                    }
                    node = node.right;
                }
            }
        }
        return root;
    }

    /** A binary search tree of n different random values from 1 to 99, inserted in random order. */
    static RefNode randomBST(long seed, int n) {
        Random random = new Random(seed);
        int[] pool = new int[99];
        for (int i = 0; i < pool.length; i++) pool[i] = i + 1;
        RefNode root = null;
        for (int i = 0; i < n; i++) {
            int j = i + random.nextInt(pool.length - i);   // pick one of the values not used yet
            int v = pool[j];
            pool[j] = pool[i];
            pool[i] = v;
            root = Ref.insert(root, v);
        }
        return root;
    }

    /** A copy of the tree with the values of two of its nodes swapped. A BST with different values stops being one. */
    static RefNode swapTwoValues(RefNode tree, long seed) {
        RefNode copy = Ref.copy(tree);
        List<RefNode> nodes = Ref.nodes(copy);
        Random random = new Random(seed);
        int a = random.nextInt(nodes.size());
        int b = random.nextInt(nodes.size() - 1);
        if (b >= a) b++;
        int v = nodes.get(a).value;
        nodes.get(a).value = nodes.get(b).value;
        nodes.get(b).value = v;
        return copy;
    }

    // ======================================================================
    //  Small helpers
    // ======================================================================

    /** A value as the report shows it. */
    static String show(Object value) {
        if (value == null) return "null";
        String s;
        try {
            s = String.valueOf(value);
        } catch (Throwable e) {
            s = "a " + value.getClass().getSimpleName();
        }
        return shorten(oneLine(s), 300);
    }

    static List<String> readLines(Path file) {
        try {
            return Arrays.asList(new String(Files.readAllBytes(file), StandardCharsets.UTF_8).split("\\R"));
        } catch (IOException e) {
            return List.of();
        }
    }

    static void deleteQuietly(Path dir) {
        if (dir == null) return;
        try (Stream<Path> paths = Files.walk(dir)) {
            for (Path p : paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) {
                Files.deleteIfExists(p);
            }
        } catch (IOException | RuntimeException e) {
            // a leftover temporary folder does no harm
        }
    }

    static String oneLine(String s) {
        return s.replaceAll("\\s*\\R\\s*", "; ").trim();
    }

    static String shorten(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "... (" + s.length() + " characters)";
    }

    static String padRight(String s, int width) {
        StringBuilder b = new StringBuilder(s);
        while (b.length() < width) b.append(' ');
        return b.toString();
    }

    static String seconds(long ms) {
        return (ms % 1000 == 0 ? String.valueOf(ms / 1000) : String.valueOf(ms / 1000.0)) + " seconds";
    }

    static String slashes(Path p) {
        return p.toString().replace('\\', '/');
    }

    static String firstWord(String s) {
        int space = s.indexOf(' ');
        return space < 0 ? s : s.substring(0, space);
    }

    static String afterFirstWord(String s) {
        int space = s.indexOf(' ');
        return space < 0 ? "" : s.substring(space + 1);
    }

    static String safeFileName(String id) {
        return id.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    static String csvField(String s) {
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    }

    // ======================================================================
    //  Building blocks
    // ======================================================================

    /** One call of a method on one tree (and, for contains, one target). */
    static final class Check {
        final RefNode tree;
        final Integer target;   // the argument of contains(); null for the other methods

        Check(RefNode tree, Integer target) {
            this.tree = tree;
            this.target = target;
        }

        /** E.g. "contains(13) on [8, 3, 10]". */
        String call(Spec spec) {
            return spec.javaName + "(" + (target == null ? "" : String.valueOf(target)) + ") on " + Ref.format(tree);
        }
    }

    /** One test case: 1 mark, earned only if every check in it is right. */
    static final class TestCase {
        final int index;            // position in TESTS
        final Spec spec;
        final int number;           // 1 to 5 within its method
        final String description;
        final List<Check> checks;

        TestCase(int index, Spec spec, int number, String description, List<Check> checks) {
            this.index = index;
            this.spec = spec;
            this.number = number;
            this.description = description;
            this.checks = checks;
        }
    }

    /** What happened in one test case, as the marker heard it from the test JVM. */
    static final class TestOutcome {
        final List<String> problems = new ArrayList<>();   // wrong answers, time-outs, a missing method
        final List<String> crashes = new ArrayList<>();    // unexpected exceptions
        String crashName;                                  // the first unexpected exception, e.g. "NullPointerException"
        boolean ended;
        boolean timedOut;
        boolean missing;
        boolean markerError;

        /** kindAndText is "FAIL text", "CRASH ExceptionName text", "TIMEOUT text", "MISSING text" or "ERROR text". */
        void add(String kindAndText) {
            String kind = firstWord(kindAndText);
            String text = afterFirstWord(kindAndText);
            switch (kind) {
                case "CRASH":
                    crash(firstWord(text), afterFirstWord(text));
                    break;
                case "TIMEOUT":
                    timeOut(text);
                    break;
                case "MISSING":
                    missing = true;
                    problems.add(text);
                    break;
                case "ERROR":
                    markerError = true;
                    problems.add("MARKER ERROR: " + text);
                    break;
                default:
                    problems.add(text);
            }
        }

        void crash(String exceptionName, String text) {
            if (crashName == null) crashName = exceptionName;
            crashes.add(text);
        }

        void timeOut(String text) {
            timedOut = true;
            problems.add(text);
        }

        boolean passed() {
            return ended && problems.isEmpty() && crashes.isEmpty();
        }

        String status() {
            if (!crashes.isEmpty()) return "CRASH";
            if (markerError) return "ERROR";
            if (timedOut) return "TIMEOUT";
            if (missing) return "MISSING";
            return passed() ? "PASS" : "FAIL";
        }

        List<String> details() {
            List<String> all = new ArrayList<>(crashes);
            all.addAll(problems);
            return all;
        }
    }

    static final class RunResult {
        final Map<Integer, TestOutcome> outcomes = new HashMap<>();
        String setupProblem;   // set if the student's class cannot be tested at all
    }

    /** What a test JVM printed for the marker. */
    static final class JvmRun {
        final List<String> lines = new ArrayList<>();
        boolean finished;      // false if it was stopped for taking too long
        String errors = "";    // what it printed on stderr
    }

    /** The file chosen for marking. */
    static final class Found {
        final String where;    // how the report names it
        final byte[] bytes;
        final List<String> notes = new ArrayList<>();

        Found(String where, byte[] bytes) {
            this.where = where;
            this.bytes = bytes;
        }
    }

    static final class Compiled {
        final List<String> errors = new ArrayList<>();
        final List<String> classNames = new ArrayList<>();   // the top-level classes in the file
        String packageName = "";
        String className = CLASS_NAME;                       // with the package, if there is one
    }

    /** The marks and the report for one submission. */
    static final class Result {
        final String id;
        final List<String> report = new ArrayList<>();
        final Map<Spec, Integer> marks = new EnumMap<>(Spec.class);
        final Set<String> notes = new LinkedHashSet<>();     // short notes for grades.csv

        Result(String id) {
            this.id = id;
        }

        int total() {
            int sum = 0;
            for (int m : marks.values()) sum += m;
            return sum;
        }
    }

    /** A problem with the submission that makes it score 0 (no BinaryTree.java, not a zip, ...). */
    static final class Problem extends Exception {
        final String note;

        Problem(String message, String note) {
            super(message);
            this.note = note;
        }
    }

    /** The student's code threw something: always an unexpected exception, unless the check says otherwise. */
    static final class StudentException extends Exception {
        final Throwable thrown;
        final String context;

        StudentException(Throwable thrown, String context) {
            super(thrown);
            this.thrown = thrown;
            this.context = context;
        }
    }

    /** The student's class cannot be tested at all (for example, the Node class was changed). */
    static final class SetupException extends Exception {
        SetupException(String message) {
            super(message);
        }
    }

    /** The student's "tree" has a cycle, or is far too big. */
    static final class NotATree extends Exception {
        NotATree(String message) {
            super(message);
        }
    }
}
