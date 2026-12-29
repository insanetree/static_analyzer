parser grammar KDPParser;

options {
  tokenVocab=KDPLexer;
  contextSuperClass=CtxExtension;
  }

compilationUnit
  : translationUnit? EOF
  ;

translationUnit
  : externalDeclaration+
  ;

externalDeclaration
  : processDefinition
  | resourceDeclaration
  ;

processDefinition
  : PROCESS ID LBRACE statementList? RBRACE
  ;

statementList
  : statement+
  ;

statement
  : functionCall SEMI
  ;

functionCall
  : designator LPAREN argumentList? RPAREN
  ;

argumentList
  : argument (COMMA argument)*
  ;

argument
  : expression
  ;

expression
  : MINUS? term (addOp term)*
  ;

term
  : factor (mulOp factor)*
  ;

factor
  : designator # designatorFactor
  | functionCall # functionCallFactor
  | INT # literalFactor
  | LBRACE expression RBRACE # expressionFactor
  ;

resourceDeclaration
  : typeId resourceId SEMI # variableDeclaration
  | typeId resourceId LBRACKET expression RBRACKET SEMI # arrayDeclaration
  | CONST typeId resourceId ASSIGN expression SEMI # constantDeclaration
  ;

designator
  : ID # symbolDesignator
  | ID LBRACE expression RBRACE # arrayDesignator
  ;

typeId
  : ID
  ;

resourceId
  : ID
  ;

addOp
  : PLUS
  | MINUS
  ;

mulOp
  : ASTERISK
  | DIV
  | MOD
  ;