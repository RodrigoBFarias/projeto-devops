package br.com.uniesp.monitor;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PriceClassifierTest {
  private BigDecimal n(String x){return new BigDecimal(x);}
  @Test void classifiesIncrease(){var r=PriceClassifier.compare(n("15"),n("10"));assertEquals("Aumentou",r.classification());assertEquals(n("50.00"),r.percent());}
  @Test void classifiesDecrease(){var r=PriceClassifier.compare(n("8"),n("10"));assertEquals("Diminuiu",r.classification());assertEquals(n("-20.00"),r.percent());}
  @Test void classifiesEqualityAsZeroPercent(){var r=PriceClassifier.compare(n("10"),n("10"));assertEquals("Sem alteração",r.classification());assertEquals(n("0.00"),r.percent());}
  @Test void firstValidPriceIsNewWithoutPercent(){var r=PriceClassifier.compare(n("3.5"),null);assertEquals("Novo",r.classification());assertNull(r.percent());}
  @Test void zeroPriceIsPending(){var r=PriceClassifier.compare(BigDecimal.ZERO,n("10"));assertEquals("Pendente",r.classification());assertNull(r.percent());}
  @Test void unassociatedItemRemainsPending(){
    ItemRepo itemRepo=mock(ItemRepo.class); when(itemRepo.findById(1L)).thenReturn(java.util.Optional.of(new ImportItem())); when(itemRepo.save(any())).thenAnswer(call->call.getArgument(0));
    MonitorController controller=new MonitorController(mock(ProductRepo.class),mock(SupplierRepo.class),mock(ImportRepo.class),itemRepo,mock(MappingRepo.class));
    var item=controller.editItem(1L,new MonitorController.ItemEdit("Açúcar", "KG", "1kg",n("20"),null));
    assertEquals("PENDENTE",item.status);
  }
}
