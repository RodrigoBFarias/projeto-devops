$ErrorActionPreference = 'Stop'
$outputDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$encoding = [System.Text.Encoding]::ASCII
$textEncoding = [System.Text.Encoding]::GetEncoding(1252)

function Escape-PdfText([string]$value) {
  $hex = [System.Convert]::ToHexString($textEncoding.GetBytes($value))
  return "<$hex>"
}
function Add-Text([System.Text.StringBuilder]$builder, [int]$x, [int]$y, [int]$size, [string]$value) {
  $escaped = Escape-PdfText $value
  [void]$builder.Append("BT /F1 $size Tf $x $y Td $escaped Tj ET`n")
}
function Add-Rule([System.Text.StringBuilder]$builder, [int]$y) {
  [void]$builder.Append("0.65 w 32 $y m 580 $y l S`n")
}
function New-QuotePdf([string]$fileName, [string]$supplier, [string]$date, [string]$layout, [object[]]$rows, [string]$revision = '') {
  $content = [System.Text.StringBuilder]::new()
  [void]$content.Append("0.12 0.31 0.26 rg 32 744 5 28 re f`n0 0 0 rg`n")
  $title = "COTAÇÃO DE PREÇOS - $supplier"
  if ($revision) { $title += " - $revision" }
  Add-Text $content 48 754 18 $title
  Add-Text $content 48 733 9 "DATA: $date  |  VALORES FICTICIOS PARA DEMONSTRACAO"
  [void]$content.Append("0.91 0.95 0.92 rg 32 680 548 26 re f`n0 0 0 rg`n")
  if ($layout -eq 'A') {
    Add-Text $content 38 690 9 'Ref. Interna'
    Add-Text $content 145 690 9 'Produto'
    Add-Text $content 408 690 9 'Unidade'
    Add-Text $content 470 690 9 'Preço KG'
    Add-Text $content 530 690 9 'Preço Fardo'
  } else {
    Add-Text $content 48 690 9 'Descrição'
    Add-Text $content 400 690 9 'ATACADO'
    Add-Text $content 500 690 9 'VAREJO'
  }
  Add-Rule $content 680
  $y = 655
  foreach ($row in $rows) {
    if ($layout -eq 'A') {
      Add-Text $content 38 $y 9 $row.Code
      Add-Text $content 145 $y 9 $row.Name
      Add-Text $content 408 $y 9 $row.Unit
      Add-Text $content 470 $y 9 $row.Price1
      Add-Text $content 530 $y 9 $row.Price2
    } else {
      Add-Text $content 48 $y 9 $row.Name
      Add-Text $content 400 $y 9 $row.Price1
      Add-Text $content 500 $y 9 $row.Price2
    }
    Add-Rule $content ($y - 9)
    $y -= 30
  }
  Add-Text $content 32 40 8 'Documento de demonstracao - sem validade comercial'

  $stream = $content.ToString()
  $streamLength = $encoding.GetByteCount($stream)
  $objects = @(
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>',
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>',
    "<< /Length $streamLength >>`nstream`n${stream}endstream"
  )

  $pdf = [System.Text.StringBuilder]::new()
  [void]$pdf.Append("%PDF-1.4`n")
  $offsets = [System.Collections.Generic.List[int]]::new()
  for ($i = 0; $i -lt $objects.Count; $i++) {
    $offsets.Add($encoding.GetByteCount($pdf.ToString()))
    [void]$pdf.Append("$($i + 1) 0 obj`n$($objects[$i])`nendobj`n")
  }
  $xrefOffset = $encoding.GetByteCount($pdf.ToString())
  [void]$pdf.Append("xref`n0 $($objects.Count + 1)`n0000000000 65535 f `n")
  foreach ($offset in $offsets) { [void]$pdf.Append(('{0:D10} 00000 n ' -f $offset) + "`n") }
  [void]$pdf.Append("trailer`n<< /Size $($objects.Count + 1) /Root 1 0 R >>`nstartxref`n$xrefOffset`n%%EOF`n")
  [System.IO.File]::WriteAllBytes((Join-Path $outputDir $fileName), $encoding.GetBytes($pdf.ToString()))
}

$a1 = @(
  @{ Code='1076'; Name='ACUCAR DE COCO'; Unit='KG'; Price1='32.00'; Price2='115.00' },
  @{ Code='1077'; Name='DOCANTE STEVIA COLOR ANDINA 40G'; Unit='UN'; Price1='78.00'; Price2='78.00' },
  @{ Code='1080'; Name='CAFE MOIDO 500G'; Unit='PCT'; Price1='28.90'; Price2='28.90' }
)
$a2 = @(
  @{ Code='1076'; Name='ACUCAR DE COCO'; Unit='KG'; Price1='34.50'; Price2='120.00' },
  @{ Code='1077'; Name='DOCANTE STEVIA COLOR ANDINA 40G'; Unit='UN'; Price1='72.00'; Price2='72.00' },
  @{ Code='1080'; Name='CAFE MOIDO 500G'; Unit='PCT'; Price1='28.90'; Price2='28.90' }
)
$b1 = @(
  @{ Name='ACUCAR DE COCO'; Price1='33.00'; Price2='35.00' },
  @{ Name='DOCANTE STEVIA COLOR ANDINA 40G'; Price1='80.00'; Price2='82.00' },
  @{ Name='CAFE MOIDO 500G'; Price1='29.50'; Price2='31.00' }
)
$b2 = @(
  @{ Name='ACUCAR DE COCO'; Price1='32.00'; Price2='36.00' },
  @{ Name='DOCANTE STEVIA COLOR ANDINA 40G'; Price1='80.00'; Price2='82.00' },
  @{ Name='CAFE MOIDO 500G'; Price1='30.50'; Price2='32.00' }
)
$pending = @(
  @{ Code='1099'; Name='FARINHA DE MANDIOCA'; Unit='KG'; Price1='0.00'; Price2='' }
)

New-QuotePdf 'Fornecedor_A_01_Formato_A.pdf' 'FORNECEDOR A' '2026-11-26' 'A' $a1
New-QuotePdf 'Fornecedor_A_02_Formato_A.pdf' 'FORNECEDOR A' '2026-11-28' 'A' $a2
New-QuotePdf 'Fornecedor_B_01_Formato_B.pdf' 'FORNECEDOR B' '2026-11-26' 'B' $b1
New-QuotePdf 'Fornecedor_B_02_Formato_B.pdf' 'FORNECEDOR B' '2026-11-28' 'B' $b2
New-QuotePdf 'Fornecedor_A_03_Pendente.pdf' 'FORNECEDOR A' '2026-11-28' 'A' $pending
New-QuotePdf 'Fornecedor_B_01_Formato_B_Corrigido.pdf' 'FORNECEDOR B' '2026-11-26' 'B' $b1 'VERSAO CORRIGIDA'
New-QuotePdf 'Fornecedor_B_02_Formato_B_Corrigido.pdf' 'FORNECEDOR B' '2026-11-28' 'B' $b2 'VERSAO CORRIGIDA'
