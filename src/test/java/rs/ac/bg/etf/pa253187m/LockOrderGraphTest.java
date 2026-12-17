package rs.ac.bg.etf.pa253187m;

import java.util.List;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTreeWalker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import rs.ac.bg.etf.pa253187m.ast.AstBuilder;
import rs.ac.bg.etf.pa253187m.ast.LockOrderGraph;
import rs.ac.bg.etf.pa253187m.symbols.Symbol;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolKind;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolType;

import static org.junit.jupiter.api.Assertions.*;

class LockOrderGraphTest {
  private AstBuilder analyze(String source) {
    KDPLexer lexer = new KDPLexer(CharStreams.fromString(source));
    KDPParser parser = new KDPParser(new CommonTokenStream(lexer));
    KDPParser.CompilationUnitContext tree = parser.compilationUnit();
    assertEquals(0, parser.getNumberOfSyntaxErrors());
    AstBuilder builder = new AstBuilder();
    ParseTreeWalker.DEFAULT.walk(builder, tree);
    return builder;
  }

  @Test
  void combinesProcessOrdersIntoCycleWithSourceLocations() {
    AstBuilder builder = analyze("""
        mutex a;
        mutex b;
        process P1 {
          lock(a);
          lock(b);
          unlock(b);
          unlock(a);
        }
        process P2 {
          lock(b);
          lock(a);
          unlock(a);
          unlock(b);
        }
        """);
    LockOrderGraph graph = builder.getLockOrderGraph();
    assertEquals(List.of("a->b:P1:5", "b->a:P2:11"),
        graph.getEdges().stream().map(edge -> edge.from().getName() + "->"
            + edge.to().getName() + ":" + edge.process().getName() + ":" + edge.line()).toList());
    assertEquals(List.of("a", "b", "a"),
        graph.findCycle().stream().map(Symbol::getName).toList());
    assertTrue(builder.getWarnings().isEmpty());
  }

  @Test
  void addsEdgesFromAllHeldMutexesAndHonorsUnlocks() {
    AstBuilder builder = analyze("""
        mutex a; mutex b; mutex c; mutex d;
        process P {
          lock(a); lock(b); lock(c);
          unlock(b); unlock(c); unlock(a);
          lock(d); unlock(d);
        }
        """);
    assertEquals(List.of("a->b", "a->c", "b->c"),
        builder.getLockOrderGraph().getEdges().stream()
            .map(edge -> edge.from().getName() + "->" + edge.to().getName()).toList());
    assertEquals(4, builder.getLockOrderGraph().getMutexes().size());
    assertTrue(builder.getLockOrderGraph().findCycle().isEmpty());
    assertTrue(builder.getWarnings().isEmpty());
  }

  @Test
  void doesNotCarryHeldMutexesBetweenProcesses() {
    AstBuilder builder = analyze("""
        mutex a; mutex b;
        process P1 { lock(a); }
        process P2 { lock(b); unlock(b); }
        """);
    assertTrue(builder.getLockOrderGraph().getEdges().isEmpty());
    assertEquals(1, builder.getWarnings().size());
    assertTrue(builder.getWarnings().get(0).contains("holding mutex a [process=P1, line=2]"));
  }

  @Test
  void warnsAboutUnlockWithoutLockAndRepeatedLock() {
    AstBuilder builder = analyze("""
        mutex a;
        process P { unlock(a); lock(a); lock(a); unlock(a); }
        """);
    assertEquals(2, builder.getWarnings().size());
    assertTrue(builder.getWarnings().get(0).contains("which is not held"));
    assertTrue(builder.getWarnings().get(1).contains("already-held non-recursive mutex"));
    assertEquals(List.of("a", "a"),
        builder.getLockOrderGraph().findCycle().stream().map(Symbol::getName).toList());
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "lock()", "lock(a, a)", "lock(1)", "lock(-a)", "lock(a + a)",
      "lock(a * a)", "lock(missing)", "lock(mutex)", "lock(P)", "lock(lock(a))",
      "unlock()", "unlock(1)", "missing(a)", "a(a)"
  })
  void rejectsInvalidCalls(String call) {
    RuntimeException error = assertThrows(RuntimeException.class,
        () -> analyze("mutex a;\nprocess P { " + call + "; }"));
    assertTrue(error.getMessage().contains("at line: 2"), error.getMessage());
  }

  @Test
  void usesSymbolIdentityRatherThanNamesForGraphNodes() {
    LockOrderGraph graph = new LockOrderGraph();
    Symbol first = new Symbol(SymbolType.MUTEX, SymbolKind.VARIABLE, "same");
    Symbol second = new Symbol(SymbolType.MUTEX, SymbolKind.VARIABLE, "same");
    Symbol process = new Symbol(SymbolType.VOID, SymbolKind.PROCESS, "P");
    graph.addEdge(first, second, process, 1);
    assertEquals(2, graph.getMutexes().size());
    assertTrue(graph.findCycle().isEmpty());
    graph.addEdge(second, first, process, 2);
    assertEquals(List.of(first, second, first), graph.findCycle());
  }

  @Test
  void preservesRepeatedEdgeEvidenceWithoutInventingCycles() {
    AstBuilder builder = analyze("""
        mutex a; mutex b;
        process P {
          lock(a); lock(b); unlock(a); unlock(b);
          lock(a); lock(b); unlock(b); unlock(a);
        }
        """);
    assertEquals(2, builder.getLockOrderGraph().getEdges().size());
    assertTrue(builder.getLockOrderGraph().findCycle().isEmpty());
  }
}
