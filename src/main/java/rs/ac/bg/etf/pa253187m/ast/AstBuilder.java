package rs.ac.bg.etf.pa253187m.ast;

import org.antlr.v4.runtime.*;
import rs.ac.bg.etf.pa253187m.symbols.*;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolKind;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolType;
import rs.ac.bg.etf.pa253187m.KDPParser;
import rs.ac.bg.etf.pa253187m.KDPParserBaseListener;
import rs.ac.bg.etf.pa253187m.KDPParser.TypeIdContext;

public class AstBuilder extends KDPParserBaseListener {
  private final SymbolTable symbolTable = new SymbolTable();
  @Override 
  public void enterCompilationUnit(KDPParser.CompilationUnitContext ctx) {
    defineBuiltins();
    symbolTable.openScope("Global scope"); // Source declarations live below the universe scope.
    System.out.println("Enter: " + ctx.getText());
  }
  @Override 
  public void exitCompilationUnit(KDPParser.CompilationUnitContext ctx) {
    System.out.println("Exit: " + ctx.getText());
    symbolTable.closeScope();
    System.out.println("Symbol table:");
    System.out.print(symbolTable.dump());
  }

  @Override
  public void enterProcessDefinition(KDPParser.ProcessDefinitionContext ctx) {
    System.out.println("Enter process: " + ctx.ID().getText());
    symbolTable.define(ctx.ID().getText(), new Symbol(SymbolType.VOID, SymbolKind.PROCESS, ctx.ID().getText()));
    symbolTable.openScope("Process " + ctx.ID().getText() + " scope");
  }
  @Override
  public void exitProcessDefinition(KDPParser.ProcessDefinitionContext ctx) {
    System.out.println("Exit process: " + ctx.ID().getText());
    symbolTable.closeScope();
  }

  @Override
  public void enterResourceDeclaration(KDPParser.ResourceDeclarationContext ctx) {

  }
  @Override
  public void exitResourceDeclaration(KDPParser.ResourceDeclarationContext ctx) {
    TypeIdContext typeId = ctx.typeId();
    String typeName = typeId.ID().getText();
    Symbol type = symbolTable.lookup(typeName);
    if(type == null) {
      throw new SemanticException(typeName + " is not defined", ctx);
    }
    if(type.getKind() != SymbolKind.TYPE) {
      throw new SemanticException("Symbol " + type.getName() + " is not a type", ctx);
    }

    String varName = ctx.resourceId().getText();
    Symbol var = symbolTable.lookup(varName);
    if(var != null) {
      throw new SemanticException("Symbol is already defined", ctx);
    }

    symbolTable.define(varName, new Symbol(type.getType(), Symbol.SymbolKind.VARIABLE, varName));
  }
  
  private void defineBuiltins() {
    symbolTable.define("mutex", new Symbol(SymbolType.MUTEX, SymbolKind.TYPE, "mutex"));
    symbolTable.define("lock", new Symbol(SymbolType.VOID, SymbolKind.FUNCTION, "lock"));
    symbolTable.define("unlock", new Symbol(SymbolType.VOID, SymbolKind.FUNCTION, "unlock"));
  }
}

class SemanticException extends RuntimeException {
  public SemanticException(String message, ParserRuleContext errorContext) {
    super(message + " at line: " + errorContext.start.getLine());
  }
}
