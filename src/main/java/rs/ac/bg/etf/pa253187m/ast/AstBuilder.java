package rs.ac.bg.etf.pa253187m.ast;

import java.util.List;

import org.antlr.v4.runtime.*;
import rs.ac.bg.etf.pa253187m.symbols.*;
import rs.ac.bg.etf.pa253187m.symbols.ConstValue.IntegerValue;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolKind;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolType;
import rs.ac.bg.etf.pa253187m.KDPParser;
import rs.ac.bg.etf.pa253187m.KDPParserBaseListener;
import rs.ac.bg.etf.pa253187m.KDPParser.ArgumentContext;
import rs.ac.bg.etf.pa253187m.KDPParser.ConstantDeclarationContext;
import rs.ac.bg.etf.pa253187m.KDPParser.ExpressionContext;
import rs.ac.bg.etf.pa253187m.KDPParser.FactorContext;
import rs.ac.bg.etf.pa253187m.KDPParser.MulOpContext;
import rs.ac.bg.etf.pa253187m.KDPParser.TermContext;
import rs.ac.bg.etf.pa253187m.KDPParser.TypeIdContext;

public class AstBuilder extends KDPParserBaseListener {
    private final SymbolTable symbolTable = new SymbolTable();
    private Symbol currentProcess;
    private Symbol lockFunction;
    private Symbol unlockFunction;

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
        currentProcess = new Symbol(SymbolType.VOID, SymbolKind.PROCESS, ctx.ID().getText());
        symbolTable.define(currentProcess.getName(), currentProcess);
        ctx.ctxSymbol = currentProcess;
        symbolTable.openScope("Process " + ctx.ID().getText() + " scope");
    }

    @Override
    public void exitProcessDefinition(KDPParser.ProcessDefinitionContext ctx) {
        System.out.println("Exit process: " + ctx.ID().getText());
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
        ctx.ctxSymbol = resource;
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
    public void exitArgument(ArgumentContext ctx) {
        ctx.ctxSymbol = ctx.expression().ctxSymbol;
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

    @Override
    public void exitFunctionCall(KDPParser.FunctionCallContext ctx) {
        Symbol function = ctx.designator().ctxSymbol;
        if (function == null || function.getKind() != SymbolKind.FUNCTION) {
            throw new SemanticException(ctx.designator().getText() + " is not a defined function", ctx);
        }
        if (function != lockFunction && function != unlockFunction) {
            return;
        }
        if (currentProcess == null) {
            throw new SemanticException("Mutex operations must occur inside a process", ctx);
        }
        if (ctx.getParent() instanceof KDPParser.FunctionCallFactorContext) {
            throw new SemanticException("Mutex operations must be standalone statements", ctx);
        }

        validateMutexArgument(ctx);
    }

    private void validateMutexArgument(KDPParser.FunctionCallContext ctx) {
        if (ctx.argumentList() == null || ctx.argumentList().argument().size() != 1) {
            throw new SemanticException("Mutex operation requires exactly one argument", ctx);
        }
        ArgumentContext argument = ctx.argumentList().argument(0);
        ExpressionContext expression = argument.expression();
        // Expression symbols currently come from the first operand, even for arithmetic.
        if (expression.MINUS() != null || expression.term().size() != 1
                || expression.term(0).factor().size() != 1
                || !(expression.term(0).factor(0) instanceof KDPParser.DesignatorFactorContext)) {
            throw new SemanticException("Mutex argument must be a mutex variable", ctx);
        }
        Symbol mutex = argument.ctxSymbol;
        if (mutex == null || mutex.getKind() != SymbolKind.VARIABLE || mutex.getType() != SymbolType.MUTEX) {
            throw new SemanticException(expression.getText() + " is not a mutex variable", ctx);
        }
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
