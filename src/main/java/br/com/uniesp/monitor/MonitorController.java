package br.com.uniesp.monitor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.annotation.Transactional;
import java.io.IOException;
import java.math.BigDecimal;
import java.security.*;
import java.util.*;

@RestController
@RequestMapping("/api")
@CrossOrigin
class MonitorController {
  private static final Logger log=LoggerFactory.getLogger(MonitorController.class);
  private final ProductRepo products; private final SupplierRepo suppliers; private final ImportRepo imports;
  private final ItemRepo items; private final MappingRepo mappings; private final PdfPriceParser parser=new PdfPriceParser();
  MonitorController(ProductRepo p,SupplierRepo s,ImportRepo i,ItemRepo it,MappingRepo m){products=p;suppliers=s;imports=i;items=it;mappings=m;}

  @GetMapping("/products") List<Product> products(){return products.findAll();}
  @PostMapping("/products") Product addProduct(@RequestBody Product p){validateProduct(p); if(p.code!=null&&!p.code.isBlank()&&products.findByCode(p.code).isPresent())throw bad("Código de produto já cadastrado");return products.save(p);}
  @PutMapping("/products/{id}") Product editProduct(@PathVariable Long id,@RequestBody Product p){Product old=products.findById(id).orElseThrow(()->bad("Produto não encontrado"));validateProduct(p);old.code=p.code;old.name=p.name;old.category=p.category;old.unit=p.unit;old.purchasePrice=p.purchasePrice;old.salePrice=p.salePrice;old.stock=p.stock;old.minStock=p.minStock;old.status=p.status;return products.save(old);}
  @DeleteMapping("/products/{id}") void deleteProduct(@PathVariable Long id){products.deleteById(id);}
  @GetMapping("/suppliers") List<Supplier> suppliers(){return suppliers.findAll();}
  @PostMapping("/suppliers") Supplier addSupplier(@RequestBody Supplier s){
    if(s.name==null||s.name.isBlank())throw bad("Nome do fornecedor é obrigatório");
    if(s.identification!=null&&s.identification.isBlank())s.identification=null;
    if(s.email!=null&&s.email.isBlank())s.email=null;
    if(suppliers.existsByNameIgnoreCase(s.name)||(s.identification!=null&&suppliers.existsByIdentification(s.identification)))throw bad("Fornecedor com nome ou identificação já cadastrado");
    return suppliers.save(s);
  }
  @PostMapping(value="/imports/preview",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional PriceImport preview(@RequestParam Long supplierId,@RequestParam MultipartFile file)throws IOException {
    Supplier supplier=suppliers.findById(supplierId).orElseThrow(()->bad("Fornecedor não encontrado")); byte[] bytes=file.getBytes();String hash=sha256(bytes);
    var previous=imports.findFirstBySupplierIdAndFileHash(supplierId,hash);
    if(previous.isPresent()&&!"PREVIEW".equals(previous.get().status))throw new ResponseStatusException(HttpStatus.CONFLICT,"Este PDF já foi importado para este fornecedor");
    PriceImport imp;
    if(previous.isPresent()) { imp=previous.get();imp.items.clear();imp.itemCount=0;imp.status="PREVIEW"; }
    else { imp=new PriceImport();imp.supplier=supplier;imp.fileHash=hash;imp.status="PREVIEW"; }
    imp.fileName=file.getOriginalFilename()==null?"arquivo.pdf":file.getOriginalFilename();imp=imports.save(imp);log.info("import_id={} event=start supplier_id={} file={}",imp.id,supplier.id,imp.fileName);
    try { for(var parsed:parser.parse(bytes)){ImportItem item=new ImportItem();item.priceImport=imp;item.description=parsed.description();item.referenceCode=parsed.reference();item.unit=parsed.unit();item.presentation=parsed.presentation();item.price=parsed.price();item.status=parsed.status();
      var mapped=mappings.findFirstBySupplierIdAndNormalizedDescriptionAndUnitIgnoreCaseAndPresentationIgnoreCase(supplier.id,PdfPriceParser.normalize(item.description),Objects.toString(item.unit,""),"");
      if(mapped.isPresent())item.product=mapped.get().product; else products.findAll().stream().filter(p->p.code!=null&&p.code.equals(item.referenceCode)||PdfPriceParser.normalize(p.name).equals(PdfPriceParser.normalize(item.description))).findFirst().ifPresent(p->item.product=p);
      if(item.product==null)item.status="PENDENTE";imp.items.add(item);}
      imp.itemCount=countProducts(imp);return imports.save(imp);
    } catch(Exception e){imp.status="FALHA";imports.save(imp);log.error("import_id={} event=failure reason={}",imp.id,e.getMessage());if(e instanceof IOException io)throw io;throw e;}
  }
  @GetMapping("/imports") List<PriceImport> imports(){return imports.findAllByOrderByCreatedAtDesc();}
  @GetMapping("/imports/{id}") PriceImport getImport(@PathVariable Long id){return imports.findById(id).orElseThrow(()->bad("Importação não encontrada"));}
  @PutMapping("/items/{id}") @Transactional ImportItem editItem(@PathVariable Long id,@RequestBody ItemEdit edit){ImportItem i=items.findById(id).orElseThrow(()->bad("Item não encontrado"));if(edit.description()!=null)i.description=edit.description();if(edit.unit()!=null)i.unit=edit.unit();if(edit.presentation()!=null)i.presentation=edit.presentation();if(edit.price()!=null)i.price=edit.price();if(edit.productId()!=null)i.product=products.findById(edit.productId()).orElseThrow(()->bad("Produto não encontrado"));i.status=i.price!=null&&i.price.signum()>0&&i.product!=null?"VALIDO":"PENDENTE";return items.save(i);}
  record ItemEdit(String description,String unit,String presentation,BigDecimal price,Long productId){}
  @PostMapping("/imports/{id}/confirm") @Transactional PriceImport confirm(@PathVariable Long id){PriceImport imp=imports.findById(id).orElseThrow(()->bad("Importação não encontrada"));if(!"PREVIEW".equals(imp.status))throw bad("Importação já concluída");
    for(ImportItem item:imp.items){if(item.price==null||item.price.signum()<=0||item.product==null){item.status="PENDENTE";item.classification="Pendente";item.icon="⚠";continue;}
      List<ImportItem> previous=items.findByProductIdAndPriceImportSupplierIdAndStatusOrderByPriceImportCreatedAtDesc(item.product.id,imp.supplier.id,"VALIDO").stream().filter(x->!x.priceImport.id.equals(imp.id)&&Objects.equals(x.unit,item.unit)&&Objects.equals(x.presentation,item.presentation)).toList();
      var result=PriceClassifier.compare(item.price,previous.isEmpty()?null:previous.get(0).price);item.status="VALIDO";item.classification=result.classification();item.icon=result.icon();item.percentChange=result.percent();
      var mapping=mappings.findFirstBySupplierIdAndNormalizedDescriptionAndUnitIgnoreCaseAndPresentationIgnoreCase(imp.supplier.id,PdfPriceParser.normalize(item.description),Objects.toString(item.unit,""),Objects.toString(item.presentation,""));
      if(mapping.isEmpty()){ProductMapping m=new ProductMapping();m.supplier=imp.supplier;m.product=item.product;m.normalizedDescription=PdfPriceParser.normalize(item.description);m.unit=Objects.toString(item.unit,"");m.presentation=Objects.toString(item.presentation,"");mappings.save(m);}
    }
    imp.itemCount=countProducts(imp);imp.status="CONCLUIDA";PriceImport saved=imports.save(imp);log.info("import_id={} event=completed item_count={} status={}",id,imp.itemCount,imp.status);return saved;
  }
  @GetMapping("/history") List<ImportItem> history(@RequestParam(required=false) Long productId,@RequestParam(required=false) Long supplierId,@RequestParam(required=false) Long importId){return items.findAll().stream().filter(i->i.priceImport.status.equals("CONCLUIDA")).filter(i->productId==null||i.product!=null&&i.product.id.equals(productId)).filter(i->supplierId==null||i.priceImport.supplier.id.equals(supplierId)).filter(i->importId==null||i.priceImport.id.equals(importId)).sorted(Comparator.comparing((ImportItem i)->i.priceImport.createdAt).reversed()).toList();}
  private static void validateProduct(Product p){if(p.name==null||p.name.isBlank())throw bad("Nome do produto é obrigatório");if(p.unit==null||p.unit.isBlank())throw bad("Unidade é obrigatória");for(BigDecimal v:List.of(n(p.purchasePrice),n(p.salePrice),n(p.stock),n(p.minStock)))if(v.signum()<0)throw bad("Valores negativos não são permitidos");}
  private static BigDecimal n(BigDecimal x){return x==null?BigDecimal.ZERO:x;}
  private static int countProducts(PriceImport imp){return (int)imp.items.stream().map(i->i.referenceCode!=null&&!i.referenceCode.isBlank()?i.referenceCode:PdfPriceParser.normalize(i.description)).distinct().count();}
  private static ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
  private static String sha256(byte[] data){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
}
