package br.com.uniesp.monitor;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

final class PdfPriceParser {
  record Parsed(String description,String reference,String unit,String presentation,BigDecimal price,String status) {}
  private static final Pattern MONEY=Pattern.compile("(?<![\\p{L}\\d])(?:R\\$\\s*)?(-?\\d{1,3}(?:[.]\\d{3})*(?:,\\d{1,2})?|-?\\d+(?:[.,]\\d{1,2})?)(?![\\p{L}\\d])");
  List<Parsed> parse(byte[] bytes) throws IOException {
    try(var doc=Loader.loadPDF(bytes)) {
      var text=new PDFTextStripper().getText(doc); var rows=new ArrayList<Parsed>();
      for(String original:text.split("\\R")) {
        String line=original.trim(); if(line.isBlank()||line.length()<4) continue;
        String norm=normalize(line);
        if(norm.contains("DESCRICAO")||norm.contains("ATACADO")||norm.contains("VAREJO")||norm.contains("PRECO")||norm.contains("PRODUTO")||norm.startsWith("REF.")) continue;
        Matcher matcher=MONEY.matcher(line); var nums=new ArrayList<String>(); int end=0;
        while(matcher.find()) { nums.add(matcher.group(1)); end=matcher.start(); }
        if(nums.isEmpty()) { if(line.matches(".*[A-Za-zÀ-ÿ]{3,}.*")) rows.add(new Parsed(line,null,null,null,null,"PENDENTE")); continue; }
        String prefix=line.substring(0,end).trim().replaceFirst("(?:\\s*[|;]?\\s*-?\\d[\\d.,]*)+$", "").replaceAll("\\s*[|;]\\s*$", "").trim(); String ref=null;
        Matcher refMatcher=Pattern.compile("^(\\d{2,})\\s*[|;]?\\s*(.+)$").matcher(prefix);
        if(refMatcher.matches()) { ref=refMatcher.group(1); prefix=refMatcher.group(2).trim(); }
        if(prefix.isBlank()||prefix.matches("(?i).*\\b(pagina|total|subtotal)\\b.*")) continue;
        BigDecimal price=parseMoney(nums.get(nums.size()-1));
        String unit=prefix.matches("(?i).*\\b(KG|UN|UND|CX|FD|PCT|LT|ML)\\s*$") ? prefix.replaceFirst("(?i).*\\b(KG|UN|UND|CX|FD|PCT|LT|ML)\\s*$","$1").toUpperCase() : null;
        rows.add(new Parsed(prefix,ref,unit,null,price,price!=null&&price.signum()>0?"VALIDO":"PENDENTE"));
      }
      return rows;
    } catch(RuntimeException ex) { throw new IOException("PDF ilegível ou protegido",ex); }
  }
  static String normalize(String s) { return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").replaceAll("[^A-Za-z0-9]+"," ").trim().toUpperCase(Locale.ROOT); }
  static BigDecimal parseMoney(String raw) {
    try { String s=raw.replace("R$","").replace(" ",""); if(s.contains(",")) s=s.replace(".","").replace(',','.'); return new BigDecimal(s); }
    catch(Exception e) { return null; }
  }
}
