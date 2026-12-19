package dev.zero.companion;
/** Recursive-descent arithmetic only; no script engine, reflection, variables or exponentials. */
final class SafeCalculator {
 private final String s;private int i=0,depth=0;private SafeCalculator(String s){this.s=s;}
 static double evaluate(String expression){if(expression==null||expression.length()>200||!expression.matches("[0-9.+*/()\\-\\s]+"))throw new IllegalArgumentException("Use numbers, +, -, *, / and parentheses.");SafeCalculator p=new SafeCalculator(expression);double n=p.sum();p.space();if(p.i!=p.s.length()||Double.isNaN(n)||Double.isInfinite(n)||Math.abs(n)>1e100)throw new IllegalArgumentException("Invalid or oversized calculation.");return n;}
 private void space(){while(i<s.length()&&Character.isWhitespace(s.charAt(i)))i++;}
 private boolean eat(char c){space();if(i<s.length()&&s.charAt(i)==c){i++;return true;}return false;}
 private double sum(){double n=product();for(;;){if(eat('+'))n+=product();else if(eat('-'))n-=product();else return n;}}
 private double product(){double n=atom();for(;;){if(eat('*'))n*=atom();else if(eat('/')){double d=atom();if(d==0)throw new IllegalArgumentException("Cannot divide by zero.");n/=d;}else return n;}}
 private double atom(){if(++depth>24)throw new IllegalArgumentException("Calculation too deeply nested.");try{if(eat('+'))return atom();if(eat('-'))return -atom();if(eat('(')){double n=sum();if(!eat(')'))throw new IllegalArgumentException("Missing closing parenthesis.");return n;}space();int start=i;while(i<s.length()&&(Character.isDigit(s.charAt(i))||s.charAt(i)=='.'))i++;if(start==i)throw new IllegalArgumentException("Expected a number.");return Double.parseDouble(s.substring(start,i));}finally{depth--;}}
}
