package br.com.uniesp.monitor;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity class Product {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
  @Column(unique=true) public String code;
  @Column(nullable=false) public String name;
  public String category;
  public String unit;
  public BigDecimal purchasePrice=BigDecimal.ZERO;
  public BigDecimal salePrice=BigDecimal.ZERO;
  public BigDecimal stock=BigDecimal.ZERO;
  public BigDecimal minStock=BigDecimal.ZERO;
  public String status="ATIVO";
  public Product() {}
}
@Entity class Supplier {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
  @Column(nullable=false,unique=true) public String name;
  @Column(unique=true) public String identification;
  public String email;
  public Supplier() {}
}
@Entity class PriceImport {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
  @ManyToOne(optional=false) public Supplier supplier;
  public LocalDateTime createdAt=LocalDateTime.now();
  public String fileName;
  @Column(length=64) public String fileHash;
  public int itemCount;
  public String status="PREVIEW";
  @OneToMany(mappedBy="priceImport",cascade=CascadeType.ALL,orphanRemoval=true,fetch=FetchType.EAGER) public java.util.List<ImportItem> items=new java.util.ArrayList<>();
  public PriceImport() {}
}
@Entity class ImportItem {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
  @ManyToOne(optional=false) @JsonIgnoreProperties("items") public PriceImport priceImport;
  @ManyToOne public Product product;
  public String description;
  public String referenceCode;
  public String unit;
  public String presentation;
  public BigDecimal price;
  public String status="PENDENTE";
  public String classification="Pendente";
  public String icon="⚠";
  public BigDecimal percentChange;
  public ImportItem() {}
}
@Entity class ProductMapping {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
  @ManyToOne(optional=false) public Supplier supplier;
  @ManyToOne(optional=false) public Product product;
  public String normalizedDescription;
  public String unit;
  public String presentation;
  public ProductMapping() {}
}
