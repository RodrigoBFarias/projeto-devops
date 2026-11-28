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
  private record NumberCell(String value,int start,int end) {}
  private enum Layout { REFERENCE, WHOLESALE_RETAIL, GENERIC }
  private static final Pattern MONEY=Pattern.compile("(?<![\\p{L}\\d.,])(?:R\\$\\s*)?(-?\\d{1,3}(?:[.,]\\d{3})*(?:[.,]\\d{1,2})?|-?\\d+(?:[.,]\\d{1,2})?)(?![\\p{L}\\d.,])");
  private static final Pattern REFERENCE=Pattern.compile("^\\s*(\\d{2,})\\s*(?:[|;]\\s*|\\s+)(.*)$");
  private static final Pattern UNIT=Pattern.compile("(?i)(?:^|\\s)(KG|UN|UND|CX|FD|PCT|LT|ML)\\s*$");

  List<Parsed> parse(byte[] bytes) throws IOException {
    try(var doc=Loader.loadPDF(bytes)) {
      String text=new PDFTextStripper().getText(doc);
      String all=normalize(text);
      Layout layout=all.contains("PRECO KG")&&all.contains("PRECO FARDO") ? Layout.REFERENCE
          : all.contains("ATACADO")&&all.contains("VAREJO") ? Layout.WHOLESALE_RETAIL : Layout.GENERIC;
      var rows=new ArrayList<Parsed>();
      for(String original:text.split("\\R")) {
        String line=original.trim();
        if(line.isBlank()||line.length()<4||isHeader(line)||isFooter(line)||isMetadata(line)) continue;
        List<NumberCell> cells=numbers(line);
        String reference=null;
        Matcher refMatcher=REFERENCE.matcher(line);
        if(refMatcher.matches()) {
          reference=refMatcher.group(1);
          cells=cells.stream().filter(c->c.start()!=0).toList();
        }
        if(cells.isEmpty()) {
          if(line.matches(".*[A-Za-zÀ-ÿ]{3,}.*")) rows.add(new Parsed(clean(line),reference,null,null,null,"PENDENTE"));
          continue;
        }
        int wanted=layout==Layout.GENERIC?1:2;
        List<NumberCell> prices=cells.size()>wanted?cells.subList(cells.size()-wanted,cells.size()):cells;
        NumberCell firstPrice=prices.get(0);
        String prefix=line.substring(0,Math.min(firstPrice.start(),line.length())).trim()
            .replaceAll("\\s*[|;]\\s*$","").trim();
        if(reference==null) {
          Matcher m=REFERENCE.matcher(prefix);
          if(m.matches()) { reference=m.group(1); prefix=m.group(2).trim(); }
        } else {
          prefix=REFERENCE.matcher(prefix).replaceFirst("$2").trim();
        }
        prefix=prefix.replaceAll("\\s*[|;]\\s*$","").trim();
        Matcher unitMatcher=UNIT.matcher(prefix);
        String unit=null;
        if(unitMatcher.find()) {
          unit=unitMatcher.group(1).toUpperCase(Locale.ROOT);
          prefix=prefix.substring(0,unitMatcher.start(1)).replaceAll("\\s*[|;]\\s*$","").trim();
        }
        String description=clean(prefix);
        if(description.isBlank()||description.matches("(?i).*(PAGINA|TOTAL|SUBTOTAL).*")) continue;

        if(layout==Layout.GENERIC) {
          add(rows,description,reference,unit,null,prices.get(prices.size()-1).value(),prices.size()>=1);
        } else if(prices.size()>=2) {
          String first=layout==Layout.REFERENCE?"Preço KG":"Atacado";
          String second=layout==Layout.REFERENCE?"Preço Fardo":"Varejo";
          add(rows,description,reference,unit,first,prices.get(prices.size()-2).value(),true);
          add(rows,description,reference,unit,second,prices.get(prices.size()-1).value(),true);
        } else {
          String presentation=layout==Layout.REFERENCE?"Preço a conferir":"Preço a conferir";
          add(rows,description,reference,unit,presentation,prices.get(0).value(),false);
        }
      }
      return rows;
    } catch(RuntimeException ex) { throw new IOException("PDF ilegível ou protegido",ex); }
  }

  private static void add(List<Parsed> rows,String description,String reference,String unit,String presentation,String raw,boolean complete) {
    BigDecimal price=parseMoney(raw);
    String status=complete&&price!=null&&price.signum()>0?"VALIDO":"PENDENTE";
    rows.add(new Parsed(description,reference,unit,presentation,price,status));
  }
  private static List<NumberCell> numbers(String line) {
    var cells=new ArrayList<NumberCell>(); Matcher m=MONEY.matcher(line);
    while(m.find()) cells.add(new NumberCell(m.group(1),m.start(),m.end()));
    return cells;
  }
  private static boolean isHeader(String line) {
    String n=normalize(line);
    boolean hasColumns=n.contains("UNIDADE")||n.contains("ATACADO")||n.contains("VAREJO")||n.contains("PRECO KG")||n.contains("PRECO FARDO");
    return hasColumns&&(n.contains("REF INTERNA")||n.startsWith("DESCRICAO")||n.startsWith("PRODUTO"));
  }
  private static boolean isFooter(String line) { return normalize(line).matches(".*\\b(PAGINA|TOTAL|SUBTOTAL)\\b.*"); }
  private static boolean isMetadata(String line) {
    String n=normalize(line);
    return n.startsWith("COTACAO")||n.startsWith("FORNECEDOR")||n.startsWith("DATA ")||n.startsWith("DOCUMENTO DE DEMONSTRACAO");
  }
  private static String clean(String s) { return s.replaceAll("\\s*[|;]\\s*"," ").replaceAll("\\s+"," ").trim(); }
  static String normalize(String s) { return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").replaceAll("[^A-Za-z0-9]+"," ").trim().toUpperCase(Locale.ROOT); }
  static BigDecimal parseMoney(String raw) {
    try {
      String s=raw.replace("R$","").replace(" ","");
      if(s.contains(",")&&s.contains(".")) {
        if(s.lastIndexOf(',')>s.lastIndexOf('.')) s=s.replace(".","").replace(',','.');
        else s=s.replace(",","");
      } else if(s.contains(",")) s=s.replace(',','.');
      return new BigDecimal(s);
    }
    catch(Exception e) { return null; }
  }
}
