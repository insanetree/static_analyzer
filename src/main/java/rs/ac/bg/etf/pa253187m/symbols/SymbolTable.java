package rs.ac.bg.etf.pa253187m.symbols;

public final class SymbolTable {
  private Scope currentScope = null;
  private int currentDepth = 0;

  public SymbolTable() {
    currentScope = new Scope(null); // Universe Scope
  }

  public void openScope() {
    Scope newScope = new Scope(currentScope);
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
}
