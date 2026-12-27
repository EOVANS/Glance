# Render the native VectorDrawable paths on Windows. All paths use absolute cubic curves.
Add-Type -AssemblyName PresentationCore,WindowsBase
$resources = Join-Path $PSScriptRoot '../app/src/main/res'
[xml]$vector = Get-Content -Raw (Join-Path $resources 'drawable/launcher_mark.xml')
[xml]$palette = Get-Content -Raw (Join-Path $resources 'values/colors.xml')
function Export-StandPlayIcon([string]$file, [double]$viewport, [bool]$round, [bool]$themed) {
    $drawing = [Windows.Media.DrawingVisual]::new()
    $dc = $drawing.RenderOpen()
    if ($round) { $dc.PushClip([Windows.Media.EllipseGeometry]::new([Windows.Point]::new(256,256),256,256)) }
    $ground = if ($themed) { '#DDE2FF' } else { $palette.resources.color.InnerText }
    $dc.DrawRectangle([Windows.Media.BrushConverter]::new().ConvertFromString($ground),$null,[Windows.Rect]::new(0,0,512,512))
    $scale = 512.0 / $viewport
    $dc.PushTransform([Windows.Media.TranslateTransform]::new(256-54*$scale,256-54*$scale))
    $dc.PushTransform([Windows.Media.ScaleTransform]::new($scale,$scale))
    foreach ($path in $vector.vector.path) {
        $color = if ($themed) { '#192B64' } else { $path.fillColor }
        $dc.DrawGeometry([Windows.Media.BrushConverter]::new().ConvertFromString($color),$null,[Windows.Media.Geometry]::Parse($path.pathData))
    }
    $dc.Pop()
    $dc.Pop()
    if ($round) { $dc.Pop() }
    $dc.Close()
    $bitmap = [Windows.Media.Imaging.RenderTargetBitmap]::new(512,512,96,96,[Windows.Media.PixelFormats]::Pbgra32)
    $bitmap.Render($drawing)
    $encoder = [Windows.Media.Imaging.PngBitmapEncoder]::new()
    $encoder.Frames.Add([Windows.Media.Imaging.BitmapFrame]::Create($bitmap))
    $stream = [System.IO.File]::Create((Join-Path $PSScriptRoot $file))
    try { $encoder.Save($stream) } finally { $stream.Dispose() }
}
Export-StandPlayIcon 'Glance-PlayStore.png' 84 $false $false
Export-StandPlayIcon 'Glance-Launcher.png' 72 $true $false
Export-StandPlayIcon 'Glance-Themed.png' 72 $true $true
