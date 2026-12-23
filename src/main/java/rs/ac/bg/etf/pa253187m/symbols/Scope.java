package rs.ac.bg.etf.pa253187m.symbols;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolType;

public class Scope {
  private Map<String, Symbol> hashTable = new LinkedHashMap<>();
  private final Scope enclosingScope;
  private final String name;
  private final List<Scope> childScopes = new ArrayList<>();

  public Scope(Scope enclosingScope) {
    this(enclosingScope, "Scope");
  }

  public Scope(Scope enclosingScope, String name) {
    this.enclosingScope = enclosingScope;
    this.name = Objects.requireNonNull(name, "name");
    if (enclosingScope != null) {
      enclosingScope.childScopes.add(this);
    }
  }

  public void define(String name, Symbol sym) {
    if (lookupLocal(name) != null) {
      throw new IllegalArgumentException("Symbol " + name + " already defined in this scope");
    }
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(sym, "sym");
    hashTable.put(name, sym);
  }

  public Symbol lookupLocal(String name) {
    return hashTable.get(name);
  }

  public Symbol lookup(String name) {
    Symbol local = lookupLocal(name);
    if (local != null || enclosingScope == null) {
      return local;
    }
    return enclosingScope.lookup(name);
  }

  public Scope getEnclosingScope() {
    return enclosingScope;
  }

  void appendDump(StringBuilder output, int depth) {
    String indent = "  ".repeat(depth);
    output.append(indent).append(name).append('\n');
    for (Symbol symbol : hashTable.values()) {
      output.append(indent).append("  ")
          .append(symbol.getName())
          .append(" | type=").append(symbol.getType())
          .append(" | kind=").append(symbol.getKind());
      if (symbol.getType() == SymbolType.ARRAY) {
        output.append(" | elementType=").append(symbol.getElementType())
              .append(" | arraySize=").append(symbol.getArraySize());
      }
      output.append('\n');
    }
    for (Scope child : childScopes) {
      child.appendDump(output, depth + 1);
    }
  }

}
