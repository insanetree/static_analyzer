package rs.ac.bg.etf.pa253187m.symbols;

public final class SymbolTable {
  private final Scope universeScope;
  private Scope currentScope = null;
  private int currentDepth = 0;

  public SymbolTable() {
    universeScope = new Scope(null, "Universe scope");
    currentScope = universeScope;
  }

  public void openScope() {
    openScope("Scope");
  }

  public void openScope(String name) {
    Scope newScope = new Scope(currentScope, name);
    currentScope = newScope;
    currentDepth++;
  }

  public void closeScope() {
    if (currentScope.getEnclosingScope() == null) {
      throw new IllegalStateException("Cannot close the universe scope");
    }
    currentScope = currentScope.getEnclosingScope();
    currentDepth--;
  }

  public Symbol lookup(String name) {
    return currentScope.lookup(name);
  }

  public void define(String name, Symbol symbol) {
    currentScope.define(name, symbol);
  }

  public String dump() {
    StringBuilder output = new StringBuilder();
    universeScope.appendDump(output, 0);
    return output.toString();
  }
}
