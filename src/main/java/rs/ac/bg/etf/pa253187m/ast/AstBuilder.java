package rs.ac.bg.etf.pa253187m.ast;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.antlr.v4.runtime.*;
import rs.ac.bg.etf.pa253187m.symbols.*;
import rs.ac.bg.etf.pa253187m.symbols.ConstValue.IntegerValue;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolKind;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolType;
import rs.ac.bg.etf.pa253187m.KDPParser;
import rs.ac.bg.etf.pa253187m.KDPParserBaseListener;
import rs.ac.bg.etf.pa253187m.KDPParser.ConstantDeclarationContext;
import rs.ac.bg.etf.pa253187m.KDPParser.ExpressionContext;
import rs.ac.bg.etf.pa253187m.KDPParser.FactorContext;
import rs.ac.bg.etf.pa253187m.KDPParser.MulOpContext;
import rs.ac.bg.etf.pa253187m.KDPParser.TermContext;
import rs.ac.bg.etf.pa253187m.KDPParser.TypeIdContext;

public class AstBuilder extends KDPParserBaseListener {
    private final SymbolTable symbolTable = new SymbolTable();
    private final LockOrderGraph lockOrderGraph = new LockOrderGraph();
    private final Set<Symbol> heldMutexes = new LinkedHashSet<>();
    private final List<String> warnings = new ArrayList<>();
    private Symbol currentProcess;
    private Symbol lockFunction;
    private Symbol unlockFunction;

    public LockOrderGraph getLockOrderGraph() {
        return lockOrderGraph;
    }

    public List<String> getWarnings() {
        return List.copyOf(warnings);
    }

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
        System.out.println("Lock-order graph:");
        System.out.print(lockOrderGraph.dump());
        for (String warning : warnings) {
            System.out.println("Warning: " + warning);
        }
        List<Symbol> cycle = lockOrderGraph.findCycle();
        if (!cycle.isEmpty()) {
            System.out.println("Warning: potential deadlock (lock-order cycle): "
                    + cycle.stream().map(Symbol::getName).collect(Collectors.joining(" -> ")));
        }
    }

    @Override
    public void enterProcessDefinition(KDPParser.ProcessDefinitionContext ctx) {
        System.out.println("Enter process: " + ctx.ID().getText());
        currentProcess = new Symbol(SymbolType.VOID, SymbolKind.PROCESS, ctx.ID().getText());
        symbolTable.define(currentProcess.getName(), currentProcess);
        heldMutexes.clear();
        symbolTable.openScope("Process " + ctx.ID().getText() + " scope");
    }

    @Override
    public void exitProcessDefinition(KDPParser.ProcessDefinitionContext ctx) {
        System.out.println("Exit process: " + ctx.ID().getText());
        for (Symbol mutex : heldMutexes) {
            warn("Process exits while holding mutex " + mutex.getName(), ctx);
        }
        heldMutexes.clear();
        currentProcess = null;
        symbolTable.closeScope();
    }

    @Override
    public void exitVariableDeclaration(KDPParser.VariableDeclarationContext ctx) {
        TypeIdContext typeId = ctx.typeId();
        String typeName = typeId.ID().getText();
        Symbol type = symbolTable.lookup(typeName);
        if (type == null) {
            throw new SemanticException(typeName + " is not defined", ctx);
        }
        if (type.getKind() != SymbolKind.TYPE) {
            throw new SemanticException("Symbol " + type.getName() + " is not a type", ctx);
        }

        String varName = ctx.resourceId().getText();
        Symbol var = symbolTable.lookup(varName);
        if (var != null) {
            throw new SemanticException("Symbol is already defined", ctx);
        }

        Symbol resource = new Symbol(type.getType(), SymbolKind.VARIABLE, varName);
        symbolTable.define(varName, resource);
        if (resource.getType() == SymbolType.MUTEX) {
            lockOrderGraph.addMutex(resource);
        }
    }

    @Override
    public void exitArrayDeclaration(KDPParser.ArrayDeclarationContext ctx) {
        TypeIdContext typeId = ctx.typeId();
        String typeName = typeId.ID().getText();
        Symbol type = symbolTable.lookup(typeName);
        ExpressionContext expressionContext = ctx.expression();
        if (type == null) {
            throw new SemanticException(typeName + " is not defined", ctx);
        }
        if (type.getKind() != SymbolKind.TYPE) {
            throw new SemanticException("Symbol " + type.getName() + " is not a type", ctx);
        }

        String varName = ctx.resourceId().getText();
        Symbol var = symbolTable.lookup(varName);
        if (var != null) {
            throw new SemanticException("Symbol is already defined", ctx);
        }

        Symbol resource = new Symbol(SymbolType.ARRAY, SymbolKind.VARIABLE, varName, type.getType(),
                ((ConstValue.IntegerValue) expressionContext.ctxSymbol.getValue()).value());
        symbolTable.define(varName, resource);
    }

    @Override
    public void exitSymbolDesignator(KDPParser.SymbolDesignatorContext ctx) {
        String symbolName = ctx.ID().getText();
        Symbol symbol = symbolTable.lookup(symbolName);
        if (symbol == null) {
            throw new SemanticException(symbolName + " is not defined", ctx);
        }
        ctx.ctxSymbol = symbol;
    }

    @Override
    public void exitLiteralFactor(KDPParser.LiteralFactorContext ctx) {
        int value = Integer.decode(ctx.INT().getText());
        Symbol executionSymbol = new Symbol(SymbolType.INTEGER, SymbolKind.CONSTANT, "intLiteral " + value);
        executionSymbol.setValue(new IntegerValue(value));
        ctx.ctxSymbol = executionSymbol;
    }

    @Override
    public void exitDesignatorFactor(KDPParser.DesignatorFactorContext ctx) {
        Symbol designatorSymbol = ctx.designator().ctxSymbol;
        ctx.ctxSymbol = designatorSymbol;
    }

    @Override
    public void exitTerm(KDPParser.TermContext ctx) {
        List<FactorContext> factorList = ctx.factor();
        List<MulOpContext> mulopList = ctx.mulOp();

        System.out.println(factorList.get(0).getText());

        ctx.ctxSymbol = factorList.get(0).ctxSymbol;
    }

    @Override
    public void exitExpression(KDPParser.ExpressionContext ctx) {
        List<TermContext> termList = ctx.term();

        ctx.ctxSymbol = termList.get(0).ctxSymbol;
    }

    @Override
    public void exitConstantDeclaration(KDPParser.ConstantDeclarationContext ctx) {
        TypeIdContext typeId = ctx.typeId();
        String typeName = typeId.ID().getText();
        Symbol type = symbolTable.lookup(typeName);
        ExpressionContext expressionContext = ctx.expression();

        if (type == null) {
            throw new SemanticException(typeName + " is not defined", ctx);
        }
        if (type.getKind() != SymbolKind.TYPE) {
            throw new SemanticException("Symbol " + type.getName() + " is not a type", ctx);
        }

        String varName = ctx.resourceId().getText();
        Symbol var = symbolTable.lookup(varName);
        if (var != null) {
            throw new SemanticException("Symbol is already defined", ctx);
        }

        Symbol resource = new Symbol(type.getType(), SymbolKind.CONSTANT, varName);

        switch (type.getType()) {
            case SymbolType.INTEGER:
                resource.setValue(new ConstValue.IntegerValue(
                        ((ConstValue.IntegerValue) expressionContext.ctxSymbol.getValue()).value()));
                break;
            default:
                throw new SemanticException(
                        "The Symbol " + varName + " of type " + type.getType() + " can not be constatnt",
                        ctx);
        }

        symbolTable.define(varName, resource);
    }

    private void warn(String message, ParserRuleContext ctx) {
        warnings.add(message + " [process=" + currentProcess.getName()
                + ", line=" + ctx.start.getLine() + "]");
    }

    private void defineBuiltins() {
        symbolTable.define("int", new Symbol(SymbolType.INTEGER, SymbolKind.TYPE, "int"));
        symbolTable.define("mutex", new Symbol(SymbolType.MUTEX, SymbolKind.TYPE, "mutex"));
        lockFunction = new Symbol(SymbolType.VOID, SymbolKind.FUNCTION, "lock");
        unlockFunction = new Symbol(SymbolType.VOID, SymbolKind.FUNCTION, "unlock");
        symbolTable.define("lock", lockFunction);
        symbolTable.define("unlock", unlockFunction);
    }
}

class SemanticException extends RuntimeException {
    public SemanticException(String message, ParserRuleContext errorContext) {
        super(message + " at line: " + errorContext.start.getLine());
    }
}
