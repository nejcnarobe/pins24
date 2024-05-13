package pins24.phase;

import java.lang.runtime.SwitchBootstraps;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import pins24.common.*;
import pins24.common.AST.AssignStmt;
import pins24.common.AST.AtomExpr;
import pins24.common.AST.BinExpr;
import pins24.common.AST.AtomExpr.Type;
import pins24.common.AST.BinExpr.Oper;
import pins24.common.AST.Expr;
import pins24.common.AST.ExprStmt;
import pins24.common.AST.FunDef;
import pins24.common.AST.IfStmt;
import pins24.common.AST.Init;
import pins24.common.AST.LetStmt;
import pins24.common.AST.MainDef;
import pins24.common.AST.NameExpr;
import pins24.common.AST.Nodes;
import pins24.common.AST.ParDef;
import pins24.common.AST.Stmt;
import pins24.common.AST.UnExpr;
import pins24.common.AST.VarDef;
import pins24.common.AST.WhileStmt;

/**
 * Sintaksni analizator.
 */
public class SynAn implements AutoCloseable {

	/** Leksikalni analizator. */
	private final LexAn lexAn;

	/**
	 * Ustvari nov sintaksni analizator.
	 * 
	 * @param srcFileName ime izvorne datoteke.
	 */
	public SynAn(final String srcFileName) {
		this.lexAn = new LexAn(srcFileName);
	}

	@Override
	public void close() {
		lexAn.close();
	}

	/**
	 * Prevzame leksikalni analizator od leksikalnega analizatorja in preveri, ali
	 * je prave vrste.
	 * 
	 * @param symbol Pricakovana vrsta leksikalnega simbola.
	 * @return Prevzeti leksikalni simbol.
	 */
	public Token check(Token.Symbol symbol) {
		final Token token = lexAn.takeToken();
		if (token.symbol() != symbol)
			throw new Report.Error(token, "Unexpected symbol '" + token.lexeme() + "'.");
		return token;
	}

	private HashMap<AST.Node, Report.Locatable> attrLoc;

	/**
	 * Opravi sintaksno analizo.
	 */
	public AST.Node parse(HashMap<AST.Node, Report.Locatable> attrLoc) {
		this.attrLoc = attrLoc;
		final AST.Nodes<AST.MainDef> defs = parseProgram();
		if (lexAn.peekToken().symbol() != Token.Symbol.EOF)
			Report.warning(lexAn.peekToken(),
				"Unexpected text '" + lexAn.peekToken().lexeme() + "...' at the end of the program.");
		return defs;
	}

	/**
	 * Opravi sintaksno analizo celega programa.
	 */
	private Nodes<MainDef> parseProgram() {
		switch(lexAn.peekToken().symbol()){
			case EOF: throw new Report.Error("Source file can't be empty!");
			default: 
				List<MainDef> defs = new ArrayList<MainDef>();
				MainDef def = parseDefinition();
				defs.add(def);
				Nodes<MainDef> p2 = parseProgram2();
				if(p2==null)
					return new Nodes<MainDef>(defs);
				else{
					defs.addAll(p2.getAll());
					return new Nodes<MainDef>(defs);
				}
		}
	}

	private Nodes<MainDef> parseProgram2(){
		switch(lexAn.peekToken().symbol()){
			case EOF: return null;
			default: return parseProgram();
		}
	}

	private MainDef parseDefinition(){
		switch(lexAn.peekToken().symbol()){
			case FUN: Token startFun = check(Token.Symbol.FUN);
				Token idF = check(Token.Symbol.IDENTIFIER);
				check(Token.Symbol.LPAREN);
				List<ParDef> params = parseParameters();
				Token endFun = check(Token.Symbol.RPAREN);
				List<Stmt> stmts = parseDefinition2();
				if(stmts==null)
					stmts = new ArrayList<AST.Stmt>();
				if(params == null)
					params = new ArrayList<AST.ParDef>();
				FunDef funDef = new FunDef(idF.lexeme(), params, stmts);
				if(stmts.size() != 0)
					attrLoc.put(funDef,new Report.Location(startFun,attrLoc.get(stmts.get(stmts.size()-1))));
				else
					attrLoc.put(funDef,new Report.Location(startFun,endFun));
				return funDef;
			case VAR: Token startVar = check(Token.Symbol.VAR);
				Token idV = check(Token.Symbol.IDENTIFIER);
				Token assign = check(Token.Symbol.ASSIGN);
				List<Init> init = parseInitializers();
				if(init==null||init.size()==0){
					init = new ArrayList<Init>();
					AtomExpr num = new AtomExpr(AtomExpr.Type.INTCONST, "1");
					AtomExpr value =  new AtomExpr(AtomExpr.Type.INTCONST, "0");
					Init initializer = new AST.Init(num,value);
					init.add(initializer);
					attrLoc.put(initializer,new Report.Location(startVar,assign));
					attrLoc.put(num,new Report.Location(0,0,0,0));
					attrLoc.put(value,new Report.Location(0,0,0,0));
					VarDef varDef = new VarDef(idV.lexeme(), init);
					attrLoc.put(varDef,new Report.Location(startVar,assign));
					return varDef;
				}
				else{
					VarDef varDef = new VarDef(idV.lexeme(), init);
					attrLoc.put(varDef,new Report.Location(startVar,attrLoc.get(init.get(init.size()-1))));
					return varDef;
				}
				
			case EOF:return null;
			default: throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s",lexAn.peekToken().lexeme()));
		}
	}

	private List<Stmt> parseDefinition2(){
		switch(lexAn.peekToken().symbol()){
			case ASSIGN: check(Token.Symbol.ASSIGN);
				return parseStatements();
			default: return null;
		}
	}

	private List<ParDef> parseParameters(){
		switch(lexAn.peekToken().symbol()){
			case IDENTIFIER:
				return parseParametersT();
			case RPAREN: return null;
			default:
			throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s. An identifier or an ) is expected.",lexAn.peekToken().lexeme()));
		}
	}

	private List<ParDef> parseParametersT(){
		switch(lexAn.peekToken().symbol()){
			case IDENTIFIER: Token id = check(Token.Symbol.IDENTIFIER);
				List<ParDef> ret = new ArrayList<ParDef>();
				ParDef par = new ParDef(id.lexeme());
				ret.add(par);
				attrLoc.put(par, id);
				List<ParDef> t2 =parseParametersT2();
				if(t2!=null)
					ret.addAll(t2);
				return ret;
			default: throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s",lexAn.peekToken().lexeme()));
		}
	}

	private List<ParDef> parseParametersT2(){
		switch(lexAn.peekToken().symbol()){
			case COMMA: check(Token.Symbol.COMMA);
				return parseParametersT();
			default: return null;
		}
	}

	//Lokacija End
	private Stmt parseStatement(){
		switch(lexAn.peekToken().symbol()){
			case IF: Token startif = check(Token.Symbol.IF);
				Expr cond = parseExpression();
				check(Token.Symbol.THEN);
				List<Stmt> thenStatements = parseStatements();
				List<Stmt> elseStatements = parseStatement3();
				Token endIf = check(Token.Symbol.END);
				if(elseStatements == null)
					elseStatements = new ArrayList<Stmt>();
				IfStmt ifStmt = new IfStmt(cond, thenStatements, elseStatements);
				attrLoc.put(ifStmt,new Report.Location(startif,endIf));
				return ifStmt;
			case WHILE: Token startWhile = check(Token.Symbol.WHILE);
				Expr wCond = parseExpression();
				check(Token.Symbol.DO);
				List<Stmt> doStatements = parseStatements();
				Token endWhile = check(Token.Symbol.END);
				WhileStmt whileStmt = new WhileStmt(wCond, doStatements);
				attrLoc.put(whileStmt,new Report.Location(startWhile,endWhile));
				return whileStmt;
			case LET: Token startLet = check(Token.Symbol.LET);
				List<MainDef> defs =parseDefinitionT();
				check(Token.Symbol.IN);
				List<Stmt> stmts = parseStatements();
				Token endLet =check(Token.Symbol.END);
				LetStmt letStmt = new LetStmt(defs, stmts);
				attrLoc.put(letStmt,new Report.Location(startLet,endLet));
				return letStmt;
			case LPAREN:case ADD:case SUB:case NOT:case PTR:case IDENTIFIER:case CHARCONST:case STRINGCONST: case INTCONST:
				Expr ex1 = parseExpression();
				Expr ex2 = parseStatement2();
				if(ex2 == null){
					ExprStmt exprStmt = new ExprStmt(ex1);
					attrLoc.put(exprStmt,new Report.Location(attrLoc.get(ex1),attrLoc.get(ex1)));
					return exprStmt;
				}
				else{
					AssignStmt assignStmt = new AssignStmt(ex1, ex2);
					attrLoc.put(assignStmt,new Report.Location(attrLoc.get(ex1),attrLoc.get(ex2)));
					return assignStmt;
				}
			default:
			if(!lexAn.peekToken().lexeme().equals("-1"))
				throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s. A statement is expected.",lexAn.peekToken().lexeme()));
			else
				throw new Report.Error(lexAn.peekToken().location(),String.format("A statement is expected."));
		}
	}

	private Expr parseStatement2(){
		switch(lexAn.peekToken().symbol()){
			case ASSIGN: check(Token.Symbol.ASSIGN);
				return parseExpression();
			default: return null;
		}
	}

	private List<Stmt> parseStatement3(){
		switch(lexAn.peekToken().symbol()){
			case END:;
				return null;
			case ELSE: check(Token.Symbol.ELSE);
				List<Stmt> ret = parseStatements();
				return ret;
			default: throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s",lexAn.peekToken().lexeme()));
		}
	}

	private List<Stmt> parseStatements(){
		List<Stmt> ret = new ArrayList<Stmt>();
		ret.add(parseStatement());
		List<Stmt> st2 = parseStatements2();
		if(st2!=null)
			ret.addAll(st2);
		return ret;
	}

	private List<Stmt> parseStatements2(){
		switch(lexAn.peekToken().symbol()){
			case COMMA: check(Token.Symbol.COMMA);
			return parseStatements();
			default: return null;
		}
	}

	private List<MainDef> parseDefinitionT(){
		List<MainDef> ret = new ArrayList<MainDef>();
		ret.add(parseDefinition());
		List<MainDef> t2 = parseDefinitionT2();
		if(t2!=null)
			ret.addAll(t2);
		return ret;
	}

	private List<MainDef> parseDefinitionT2(){
		switch(lexAn.peekToken().symbol()){
			case FUN: case VAR: 
				return parseDefinitionT();
			default: return null;
		}
	}

	private Expr parseExpression(){
		switch(lexAn.peekToken().symbol()){
			case THEN: case DO: case EOF:
				if(!lexAn.peekToken().lexeme().equals("-1"))
					throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s. An expression is expected.",lexAn.peekToken().lexeme()));
				else
				throw new Report.Error(lexAn.peekToken().location(),String.format("An expression is expected."));
			default:
				return parseOr();
		}
	}


	private Expr parseOr(){
		Expr and = parseAnd();
		Expr ret = parseOr2(and);
		return ret;
	}

	private Expr parseOr2(Expr in){
		switch(lexAn.peekToken().symbol()){
			case OR: check(Token.Symbol.OR);
				Expr oAnd = parseAnd();
				BinExpr retO = new BinExpr(BinExpr.Oper.OR, in ,oAnd);
				attrLoc.put(retO,new Report.Location(attrLoc.get(in),attrLoc.get(oAnd)));
				Expr oOr2 = parseOr2(retO);
				return oOr2;
				/*
			case LPAREN: check(Token.Symbol.LPAREN);
			check(Token.Symbol.OR);
			parseAnd();
			parseOr2();
			check(Token.Symbol.RPAREN);
			*/
			default: return in;
		}
	}

	private Expr parseAnd(){
		Expr comp = parseCompare();
		Expr ret = parseAnd2(comp);
		return ret;
	}

	private Expr parseAnd2(Expr in){
		switch(lexAn.peekToken().symbol()){
			case AND: check(Token.Symbol.AND);
				Expr aCom = parseCompare();
				BinExpr retA = new BinExpr(BinExpr.Oper.AND, in ,aCom);
				attrLoc.put(retA,new Report.Location(attrLoc.get(in),attrLoc.get(aCom)));
				Expr aAnd2 = parseAnd2(retA);
				return aAnd2;
			default: return in;
		}
	}

	private Expr parseCompare(){
		Expr add = parseAdditive();
		Expr ret = parseCompare2(add);
		return ret;
	}

	private Expr parseCompare2(Expr in){
		switch(lexAn.peekToken().symbol()){
			case EQU: check(Token.Symbol.EQU);
				Expr equ = parseAdditive();
				BinExpr retEqu = new BinExpr(BinExpr.Oper.EQU, in ,equ);
				attrLoc.put(retEqu,new Report.Location(attrLoc.get(in),attrLoc.get(equ)));
				return retEqu;
			case NEQ: check(Token.Symbol.NEQ);
				Expr neq = parseAdditive();
				BinExpr retNeq = new BinExpr(BinExpr.Oper.NEQ, in ,neq);
				attrLoc.put(retNeq,new Report.Location(attrLoc.get(in),attrLoc.get(neq)));
				return retNeq;
			case GTH: check(Token.Symbol.GTH);
				Expr gth = parseAdditive();
				BinExpr retGth = new BinExpr(BinExpr.Oper.GTH, in ,gth);
				attrLoc.put(retGth,new Report.Location(attrLoc.get(in),attrLoc.get(gth)));
				return retGth;
			case LTH: check(Token.Symbol.LTH);
				Expr lth = parseAdditive();
				BinExpr retLth = new BinExpr(BinExpr.Oper.LTH, in ,lth);
				attrLoc.put(retLth,new Report.Location(attrLoc.get(in),attrLoc.get(lth)));
				return retLth;
			case LEQ: check(Token.Symbol.LEQ);
				Expr leq = parseAdditive();
				BinExpr retLeq = new BinExpr(BinExpr.Oper.LEQ, in ,leq);
				attrLoc.put(retLeq,new Report.Location(attrLoc.get(in),attrLoc.get(leq)));
				return retLeq;
			case GEQ: check(Token.Symbol.GEQ);
				Expr geq = parseAdditive();
				BinExpr retGeq = new BinExpr(BinExpr.Oper.GEQ, in ,geq);
				attrLoc.put(retGeq,new Report.Location(attrLoc.get(in),attrLoc.get(geq)));
				return retGeq;
			default: return in;
		}
	}

	private Expr parseAdditive(){
		Expr mul = parseMultiplative();
		Expr ret = parseAdditive2(mul);
		return ret;
	}

	private Expr parseAdditive2(Expr in){
		switch(lexAn.peekToken().symbol()){
			case ADD: check(Token.Symbol.ADD);
				Expr aMul = parseMultiplative();
				BinExpr retA = new BinExpr(BinExpr.Oper.ADD, in ,aMul);
				attrLoc.put(retA,new Report.Location(attrLoc.get(in),attrLoc.get(aMul)));
				Expr aAdd2 = parseAdditive2(retA);
				return aAdd2;
			case SUB: check(Token.Symbol.SUB);
				Expr sMul = parseMultiplative();
				BinExpr retS = new BinExpr(BinExpr.Oper.SUB, in ,sMul);
				attrLoc.put(retS,new Report.Location(attrLoc.get(in),attrLoc.get(sMul)));
				Expr sAdd2 = parseAdditive2(retS);
				return sAdd2;
			default: return in;
		}
	}

	private Expr parseMultiplative(){
		Expr pref = parsePrefix();
		Expr ret = parseMultiplative2(pref);
		return ret;
	}

	private Expr parseMultiplative2(Expr in){
		switch(lexAn.peekToken().symbol()){
			case MUL: check(Token.Symbol.MUL);
				Expr mPref = parsePrefix();
				BinExpr retM = new BinExpr(BinExpr.Oper.MUL, in ,mPref);
				attrLoc.put(retM,new Report.Location(attrLoc.get(in),attrLoc.get(mPref)));
				Expr mMul2 = parseMultiplative2(retM);
				return mMul2;
			case DIV: check(Token.Symbol.DIV);
				Expr dPref = parsePrefix();
				BinExpr retD = new BinExpr(BinExpr.Oper.DIV, in ,dPref);
				attrLoc.put(retD,new Report.Location(attrLoc.get(in),attrLoc.get(dPref)));
				Expr dMul2 = parseMultiplative2(retD);
				return dMul2;
			case MOD: check(Token.Symbol.MOD);
				Expr moPref = parsePrefix();
				BinExpr retMo = new BinExpr(BinExpr.Oper.MOD, in ,moPref);
				attrLoc.put(retMo,new Report.Location(attrLoc.get(in),attrLoc.get(moPref)));
				Expr moMul2 = parseMultiplative2(retMo);
				return moMul2;
			default: return in;
		}
	}

	private Expr parsePrefix(){
		switch(lexAn.peekToken().symbol()){
			case NOT: check(Token.Symbol.NOT);
				Expr nTmp =parsePrefix();
				Expr nElem = new AST.UnExpr(AST.UnExpr.Oper.NOT,nTmp);
				attrLoc.put(nElem,new Report.Location(attrLoc.get(nTmp).location().begLine(), attrLoc.get(nTmp).location().begColumn()-1, attrLoc.get(nTmp).location().endLine(), attrLoc.get(nTmp).location().endColumn()));
				return nElem;
			case ADD: check(Token.Symbol.ADD);
				Expr aTmp =parsePrefix();
				Expr aElem = new AST.UnExpr(AST.UnExpr.Oper.ADD,aTmp);
				attrLoc.put(aElem,new Report.Location(attrLoc.get(aTmp).location().begLine(), attrLoc.get(aTmp).location().begColumn()-1, attrLoc.get(aTmp).location().endLine(), attrLoc.get(aTmp).location().endColumn()));
				return aElem;
			case SUB: check(Token.Symbol.SUB);
				Expr sTmp =parsePrefix();
				Expr sElem = new AST.UnExpr(AST.UnExpr.Oper.SUB,sTmp);
				attrLoc.put(sElem,new Report.Location(attrLoc.get(sTmp).location().begLine(), attrLoc.get(sTmp).location().begColumn()-1, attrLoc.get(sTmp).location().endLine(), attrLoc.get(sTmp).location().endColumn()));
				return sElem;
			case PTR: check(Token.Symbol.PTR);
				Expr pTmp =parsePrefix();
				Expr pElem = new AST.UnExpr(AST.UnExpr.Oper.MEMADDR,pTmp);
				attrLoc.put(pElem,new Report.Location(attrLoc.get(pTmp).location().begLine(), attrLoc.get(pTmp).location().begColumn()-1, attrLoc.get(pTmp).location().endLine(), attrLoc.get(pTmp).location().endColumn()));
				return pElem;
			default: return parsePostfix();
		}
	}

	private Expr parsePostfix(){
		Expr elem = parseElement();
		int postfixes = parsePostfix2();
		if(postfixes==0)
			return elem;
		else{
			for(int i=0;i<postfixes;i++){
				Expr elem1 = elem;
				elem = new AST.UnExpr(UnExpr.Oper.VALUEAT,elem);
				attrLoc.put(elem,new Report.Location(attrLoc.get(elem1).location().begLine(),attrLoc.get(elem1).location().begColumn(),attrLoc.get(elem1).location().endLine(),attrLoc.get(elem1).location().endColumn()+1+i));
			}
			return elem;
		}
	}

	private int parsePostfix2(){
		switch(lexAn.peekToken().symbol()){
			case PTR: check(Token.Symbol.PTR);
				return parsePostfix2() + 1;
			default: return 0;
		}
	}

	private Expr parseElement(){
		switch(lexAn.peekToken().symbol()){
			case IDENTIFIER: Token identifier = check(Token.Symbol.IDENTIFIER);
				List<Expr> elem1 = parseElement1(); //
				if(elem1==null){
					AST.VarExpr vExp = new AST.VarExpr(identifier.lexeme());
					attrLoc.put(vExp,identifier);
					return vExp;
				}
				else{
					AST.CallExpr cExp = new AST.CallExpr(identifier.lexeme(), elem1);
					if(elem1.size()==0)
						attrLoc.put(cExp,new Report.Location(identifier.location().begLine(),identifier.location().begColumn(),identifier.location().endLine(),identifier.location().endColumn()+2));
					else
						attrLoc.put(cExp,new Report.Location(identifier.location().begLine(),identifier.location().begColumn(),attrLoc.get(elem1.getLast()).location().endLine(),attrLoc.get(elem1.getLast()).location().endColumn()+1));
					return cExp;
				}
			case LPAREN: Token lp = check(Token.Symbol.LPAREN);
			Expr ex = parseExpression();
			Token rp = check(Token.Symbol.RPAREN);
			attrLoc.put(ex,new Report.Location(lp,rp));
			return ex;
			default: return parseConst();
		}
		
	}

	private List<Expr> parseElement1(){
		switch(lexAn.peekToken().symbol()){
			case LPAREN:check(Token.Symbol.LPAREN);
				List<Expr> ret = parseArguments();
				if(ret == null)
				ret = new ArrayList<Expr>();
				check(Token.Symbol.RPAREN);
				return ret;
			default:return null;
		}
	}

	private List<Expr> parseArguments(){
		switch(lexAn.peekToken().symbol()){
			case LPAREN: case INTCONST: case STRINGCONST: case CHARCONST: case IDENTIFIER: case ADD: case SUB: case NOT: case PTR:
				return parseExpressionT();
			default:return null;
		}
	}

	private List<Expr> parseExpressionT(){
		List<Expr> ret = new ArrayList<Expr>();
		ret.add(parseExpression());
		List<Expr> t2 = parseExpressionT2();
		if(t2!=null)
			ret.addAll(t2);
		return ret;
	}

	private List<Expr> parseExpressionT2(){
		switch(lexAn.peekToken().symbol()){
			case COMMA: check(Token.Symbol.COMMA);
				return parseExpressionT();
			default:return null;
		}
	}

	private List<Init> parseInitializers(){
		switch(lexAn.peekToken().symbol()){
			case INTCONST: case STRINGCONST: case CHARCONST:
				List<Init> ret = parseInitializersT();
				return ret;
			default:return null;
		}
	}

	private List<Init> parseInitializersT(){
		List<Init> ret = new ArrayList<Init>();
		Init init = parseInitializer();
		ret.add(init);
		attrLoc.put(init,new Report.Location(attrLoc.get(init),attrLoc.get(init)));
		List<Init> t2 = parseInitializersT2();
		if(t2!=null)
			ret.addAll(t2);
		return ret;
	}

	private List<Init> parseInitializersT2(){
		switch(lexAn.peekToken().symbol()){
			case COMMA: check(Token.Symbol.COMMA);
				return parseInitializersT();
			default:return null;
		}
	}

	private AST.Init parseInitializer(){
		switch(lexAn.peekToken().symbol()){
			case CHARCONST: Token cConst =  check(Token.Symbol.CHARCONST);
				AtomExpr charConst = new AtomExpr(Type.CHRCONST, cConst.lexeme());
				AST.Init chrInit = new AST.Init(new AtomExpr(Type.INTCONST, "1"),charConst);
				attrLoc.put(charConst,cConst);
				attrLoc.put(chrInit,cConst);
				return chrInit;
			case STRINGCONST: Token sConst = check(Token.Symbol.STRINGCONST);
				AtomExpr stringConst = new AtomExpr(Type.STRCONST, sConst.lexeme());
				AST.Init strInit = new AST.Init(new AtomExpr(Type.INTCONST, "1"),stringConst);
				attrLoc.put(stringConst,sConst);
				attrLoc.put(strInit,sConst);
				return strInit;
			case INTCONST: Token iConst = check(Token.Symbol.INTCONST);
				AtomExpr init2 = parseInitializer2();
				if(init2==null){
					AtomExpr intConst = new AtomExpr(Type.INTCONST, iConst.lexeme());
					AST.Init intInit = new AST.Init(new AtomExpr(Type.INTCONST, "1"),intConst);
					attrLoc.put(intConst,iConst);
					attrLoc.put(intInit,iConst);
					return intInit;
				}
				else{
					AST.Init intInit = new AST.Init(new AtomExpr(Type.INTCONST, iConst.lexeme()),init2);
					attrLoc.put(intInit,new Report.Location(iConst, attrLoc.get(init2)));
					return intInit;
				}
			default: throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s",lexAn.peekToken().lexeme()));
		}
	}

	private AtomExpr parseInitializer2(){
		switch(lexAn.peekToken().symbol()){
			case MUL: check(Token.Symbol.MUL);
				return parseConst();
			default:return null;
		}
	}

	private AtomExpr parseConst(){
		switch(lexAn.peekToken().symbol()){
			case CHARCONST:
				Token cConst = check(Token.Symbol.CHARCONST);
				AtomExpr retChar = new AtomExpr(Type.CHRCONST, cConst.lexeme());
				attrLoc.put(retChar, cConst);
				return retChar;
			case STRINGCONST: 
				Token sConst = check(Token.Symbol.STRINGCONST);
				AtomExpr retString = new AtomExpr(Type.STRCONST, sConst.lexeme());
				attrLoc.put(retString,sConst);
				return retString;
			case INTCONST: 
				Token iConst = check(Token.Symbol.INTCONST);
				AtomExpr retInt = new AtomExpr(Type.INTCONST, iConst.lexeme());
				attrLoc.put(retInt,iConst);
				return retInt;
			default: throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s",lexAn.peekToken().lexeme()));
		}
	}

	/*
	parseAssign(); // TODO: nadomesti z ustrezno metodo
		return;
	 * Metode parseAssign, parseVal in parseAdds predstavljajo
	 * implementacijo sintaksnega analizatorja za gramatiko
	 *
	 * 
	 * assign -> ID ASSIGN val .
	 * val -> INTCONST ops .
	 * ops -> .
	 * ops -> ADD ops .
         * ops -> SUB ops .
	 * 
	 * Te produkcije _niso_ del gramatike za PINS'24, ampak
	 * so namenjene zgolj in samo ilustraciji, kako se
	 * napise majhen sintaksni analizator.
	 */

	private void parseAssign() {
		switch (lexAn.peekToken().symbol()) {
		case IDENTIFIER:
			check(Token.Symbol.IDENTIFIER);
			check(Token.Symbol.ASSIGN);
			parseVal();
			return;
		default:
			throw new Report.Error(lexAn.peekToken(), "An identifier expected.");
		}
	}

	private void parseVal() {
		switch (lexAn.peekToken().symbol()) {
		case INTCONST:
			check(Token.Symbol.INTCONST);
			parseAdds();
			return;
		default:
			throw new Report.Error(lexAn.peekToken(), "An integer constant expected.");
		}
	}

	private void parseAdds() {
		switch (lexAn.peekToken().symbol()) {
		case ADD:
			check(Token.Symbol.ADD);
			parseAdds();
			return;
		case SUB:
			check(Token.Symbol.SUB);
			parseAdds();
			return;
		case EOF:
			return;
		default:
			throw new Report.Error(lexAn.peekToken(), "An operator expected.");
		}
	}

	// --- ZAGON ---

	/**
	 * Zagon sintaksnega analizatorja kot samostojnega programa.
	 * 
	 * @param cmdLineArgs Argumenti v ukazni vrstici.
	 */
	public static void main(final String[] cmdLineArgs) {
		System.out.println("This is PINS'24 compiler (syntax analysis):");

		try {
			if (cmdLineArgs.length == 0)
				throw new Report.Error("No source file specified in the command line.");
			if (cmdLineArgs.length > 1)
				Report.warning("Unused arguments in the command line.");

			try (SynAn synAn = new SynAn(cmdLineArgs[0])) {
				//synAn.parse();
			}

			// Upajmo, da kdaj pridemo to te tocke.
			// A zavedajmo se sledecega:
			// 1. Prevod je zaradi napak v programu lahko napacen :-o
			// 2. Izvorni program se zdalec ni tisto, kar je programer hotel, da bi bil ;-)
			Report.info("Done.");
		} catch (Report.Error error) {
			// Izpis opisa napake.
			System.err.println(error.getMessage());
			System.exit(1);
		}
	}

}
