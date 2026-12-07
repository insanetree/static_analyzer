package rs.ac.bg.etf.pa253187m.ast;

import rs.ac.bg.etf.pa253187m.symbols.*;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolKind;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolType;
import rs.ac.bg.etf.pa253187m.KDPParser;
import rs.ac.bg.etf.pa253187m.KDPParserBaseListener;

public class AstBuilder extends KDPParserBaseListener {
  private final SymbolTable symbolTable = new SymbolTable();
  @Override 
  public void enterCompilationUnit(KDPParser.CompilationUnitContext ctx) {
    defineBuiltins();
    symbolTable.openScope(); // Source declarations live below the universe scope.
    System.out.println("Enter: " + ctx.getText());
  }
  @Override 
  public void exitCompilationUnit(KDPParser.CompilationUnitContext ctx) {
    System.out.println("Exit: " + ctx.getText());
    symbolTable.closeScope();
  }

  private void defineBuiltins() {
    symbolTable.define("mutex", new Symbol(SymbolType.MUTEX, SymbolKind.TYPE, "mutex"));
    symbolTable.define("lock", new Symbol(SymbolType.VOID, SymbolKind.FUNCTION, "lock"));
    symbolTable.define("unlock", new Symbol(SymbolType.VOID, SymbolKind.FUNCTION, "unlock"));
  }
}
