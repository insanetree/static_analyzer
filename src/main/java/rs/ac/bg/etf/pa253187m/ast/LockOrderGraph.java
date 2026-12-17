package rs.ac.bg.etf.pa253187m.ast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import rs.ac.bg.etf.pa253187m.symbols.Symbol;

public final class LockOrderGraph {
  public record Edge(Symbol from, Symbol to, Symbol process, int line) {}

  private final Map<Symbol, Set<Symbol>> successors = new LinkedHashMap<>();
  private final List<Edge> edges = new ArrayList<>();

  public void addMutex(Symbol mutex) {
    successors.computeIfAbsent(mutex, ignored -> new LinkedHashSet<>());
  }

  public void addEdge(Symbol from, Symbol to, Symbol process, int line) {
    addMutex(from);
    addMutex(to);
    successors.get(from).add(to);
    edges.add(new Edge(from, to, process, line));
  }

  public Set<Symbol> getMutexes() {
    return Collections.unmodifiableSet(successors.keySet());
  }

  public List<Edge> getEdges() {
    return List.copyOf(edges);
  }

  // Return one cycle, repeating the starting mutex at the end.
  public List<Symbol> findCycle() {
    Set<Symbol> visited = new LinkedHashSet<>();
    List<Symbol> path = new ArrayList<>();
    for (Symbol mutex : successors.keySet()) {
      List<Symbol> cycle = findCycle(mutex, visited, path);
      if (!cycle.isEmpty()) {
        return cycle;
      }
    }
    return List.of();
  }

  private List<Symbol> findCycle(Symbol mutex, Set<Symbol> visited, List<Symbol> path) {
    int cycleStart = path.indexOf(mutex);
    if (cycleStart >= 0) {
      List<Symbol> cycle = new ArrayList<>(path.subList(cycleStart, path.size()));
      cycle.add(mutex);
      return List.copyOf(cycle);
    }
    if (!visited.add(mutex)) {
      return List.of();
    }
    path.add(mutex);
    for (Symbol next : successors.get(mutex)) {
      List<Symbol> cycle = findCycle(next, visited, path);
      if (!cycle.isEmpty()) {
        return cycle;
      }
    }
    path.remove(path.size() - 1);
    return List.of();
  }

  public String dump() {
    StringBuilder output = new StringBuilder();
    for (Symbol mutex : successors.keySet()) {
      output.append("  Mutex ").append(mutex.getName()).append('\n');
    }
    for (Edge edge : edges) {
      output.append("  ").append(edge.from().getName())
          .append(" -> ").append(edge.to().getName())
          .append(" [process=").append(edge.process().getName())
          .append(", line=").append(edge.line()).append("]\n");
    }
    return output.toString();
  }
}
