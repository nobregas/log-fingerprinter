package com.analyzer.lexer;

%%

%class LogLexer
%public
%unicode
%int
%buffer 4096

%{
  private StringBuilder fingerprint = new StringBuilder();

  public String getFingerprint() {
      return fingerprint.toString();
  }
%}

// Return
%eofval{
  return -1;
%eofval}

// --- Definições ---
Digit = [0-9]
Hex   = [0-9a-fA-F]
IP    = {Digit}{1,3}"."{Digit}{1,3}"."{Digit}{1,3}"."{Digit}{1,3}
Integer = {Digit}+ 
UUID = {Hex}{8}"-"{Hex}{4}"-"{Hex}{4}"-"{Hex}{4}"-"{Hex}{12}
QuotedString = \"[^\"\n]*\"
%%

// --- Rules ---
{UUID} { fingerprint.append("{UUID}"); }
{IP} { fingerprint.append("{IP}"); }

{Integer} { fingerprint.append("{NUMBER}"); }
// {QuotedString} { fingerprint.append("\"{STRING}\""); }

[^0-9a-fA-F\"\n]+ { fingerprint.append(yytext()); }
.|\n { fingerprint.append(yytext()); }