package br.com.uniesp.monitor;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

interface ProductRepo extends JpaRepository<Product,Long> { Optional<Product> findByCode(String code); }
interface SupplierRepo extends JpaRepository<Supplier,Long> {
  boolean existsByNameIgnoreCase(String name);
  boolean existsByIdentification(String identification);
}
interface ImportRepo extends JpaRepository<PriceImport,Long> {
  boolean existsBySupplierIdAndFileHash(Long supplierId,String hash);
  Optional<PriceImport> findFirstBySupplierIdAndFileHash(Long supplierId,String hash);
  List<PriceImport> findAllByOrderByCreatedAtDesc();
}
interface ItemRepo extends JpaRepository<ImportItem,Long> {
  List<ImportItem> findByProductIdAndPriceImportSupplierIdAndStatusOrderByPriceImportCreatedAtDesc(Long productId,Long supplierId,String status);
  List<ImportItem> findByPriceImportId(Long importId);
}
interface MappingRepo extends JpaRepository<ProductMapping,Long> {
  Optional<ProductMapping> findFirstBySupplierIdAndNormalizedDescriptionAndUnitIgnoreCaseAndPresentationIgnoreCase(Long supplierId,String description,String unit,String presentation);
}
