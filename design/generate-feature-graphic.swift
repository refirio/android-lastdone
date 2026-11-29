import CoreGraphics
import CoreText
import Foundation
import ImageIO
import UniformTypeIdentifiers

let arguments = CommandLine.arguments
guard arguments.count == 4 || arguments.count == 5 else {
    fatalError("Usage: swift generate-feature-graphic.swift regular.otf bold.otf output.png [preview-directory]")
}
let colorSpace = CGColorSpace(name: CGColorSpace.sRGB)!

func color(_ rgb: UInt32, alpha: CGFloat = 1) -> CGColor {
    let r = CGFloat((rgb >> 16) & 255) / 255
    let g = CGFloat((rgb >> 8) & 255) / 255
    let b = CGFloat(rgb & 255) / 255
    return CGColor(srgbRed: r, green: g, blue: b, alpha: alpha)
}

func canvas(_ width: Int, _ height: Int) -> CGContext {
    CGContext(data: nil, width: width, height: height, bitsPerComponent: 8,
              bytesPerRow: width * 4, space: colorSpace,
              bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
}

func save(_ image: CGImage, to url: URL) {
    let destination = CGImageDestinationCreateWithURL(url as CFURL, UTType.png.identifier as CFString, 1, nil)!
    CGImageDestinationAddImage(destination, image, nil)
    precondition(CGImageDestinationFinalize(destination), "Could not write \(url.path)")
}

func font(_ file: String, size: CGFloat, name: String) -> CTFont {
    guard let provider = CGDataProvider(url: URL(fileURLWithPath: file) as CFURL),
          let base = CGFont(provider), base.postScriptName as String? == name else {
        fatalError("Expected \(name) at \(file)")
    }
    return CTFontCreateWithGraphicsFont(base, size, nil, nil)
}

func label(_ text: String, font: CTFont, tint: CGColor, at baseline: CGPoint, in context: CGContext) {
    let attributes: [NSAttributedString.Key: Any] = [
        NSAttributedString.Key(kCTFontAttributeName as String): font,
        NSAttributedString.Key(kCTForegroundColorAttributeName as String): tint,
        NSAttributedString.Key(kCTLanguageAttributeName as String): "ja"
    ]
    let line = CTLineCreateWithAttributedString(NSAttributedString(string: text, attributes: attributes))
    context.saveGState()
    context.translateBy(x: baseline.x, y: baseline.y)
    context.scaleBy(x: 1, y: -1)
    context.textMatrix = .identity
    context.textPosition = .zero
    CTLineDraw(line, context)
    context.restoreGState()
}

let graphic = canvas(1024, 500)
graphic.translateBy(x: 0, y: 500)
graphic.scaleBy(x: 1, y: -1)
let background = CGGradient(colorsSpace: colorSpace, colors: [
    color(0x249F9D), color(0x087F96), color(0x07617E), color(0x07435E)
] as CFArray, locations: [0, 0.31, 0.64, 1])!
graphic.drawLinearGradient(background, start: CGPoint(x: 0, y: 0), end: CGPoint(x: 1024, y: 500),
                           options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])

// Trace the ring, clockwise arrow and hands in the 512px icon's coordinate space.
graphic.saveGState()
graphic.translateBy(x: 110, y: 84)
graphic.scaleBy(x: 0.65, y: 0.65)
let white = color(0xFFFFFF)
func ring(from start: CGFloat, to end: CGFloat) -> CGPath {
    let path = CGMutablePath()
    path.addArc(center: CGPoint(x: 255, y: 256), radius: 158,
                startAngle: start * .pi / 180, endAngle: end * .pi / 180, clockwise: false)
    return path.copy(strokingWithWidth: 31, lineCap: .butt, lineJoin: .round, miterLimit: 1)
}

graphic.saveGState()
graphic.addPath(ring(from: -11, to: 44))
graphic.clip()
let fade = CGGradient(colorsSpace: colorSpace, colors: [color(0xFFFFFF, alpha: 0), white] as CFArray,
                      locations: [0, 1])!
graphic.drawLinearGradient(fade, start: CGPoint(x: 0, y: 222), end: CGPoint(x: 0, y: 331),
                           options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])
graphic.restoreGState()
graphic.setFillColor(white)
graphic.addPath(ring(from: 40, to: 322))
graphic.fillPath()

let arrow = CGMutablePath()
arrow.move(to: CGPoint(x: 338, y: 177))
arrow.addLine(to: CGPoint(x: 404, y: 136))
arrow.addQuadCurve(to: CGPoint(x: 410, y: 141), control: CGPoint(x: 411, y: 133))
arrow.addLine(to: CGPoint(x: 408, y: 205))
arrow.addQuadCurve(to: CGPoint(x: 402, y: 210), control: CGPoint(x: 408, y: 213))
arrow.addLine(to: CGPoint(x: 340, y: 186))
arrow.addQuadCurve(to: CGPoint(x: 338, y: 177), control: CGPoint(x: 331, y: 183))
arrow.closeSubpath()
graphic.addPath(arrow)
graphic.fillPath()

graphic.setStrokeColor(white)
graphic.setLineCap(.round)
graphic.setLineWidth(22)
graphic.move(to: CGPoint(x: 255, y: 173))
graphic.addLine(to: CGPoint(x: 255, y: 266))
graphic.strokePath()
graphic.setLineWidth(19)
graphic.move(to: CGPoint(x: 255, y: 266))
graphic.addLine(to: CGPoint(x: 338, y: 228))
graphic.strokePath()
graphic.fillEllipse(in: CGRect(x: 235, y: 246, width: 40, height: 40))
graphic.restoreGState()

label("最後にいつやった？", font: font(arguments[2], size: 49, name: "NotoSansCJKjp-Bold"),
      tint: white, at: CGPoint(x: 431, y: 244), in: graphic)
label("前回の実施日をひと目で。", font: font(arguments[1], size: 28, name: "NotoSansCJKjp-Regular"),
      tint: color(0xF3FCFF), at: CGPoint(x: 433, y: 295), in: graphic)

let image = graphic.makeImage()!
let output = URL(fileURLWithPath: arguments[3])
save(image, to: output)

if arguments.count == 5 {
    let directory = URL(fileURLWithPath: arguments[4], isDirectory: true)
    for (width, height) in [(512, 250), (256, 125)] {
        let preview = canvas(width, height)
        preview.interpolationQuality = .high
        preview.draw(image, in: CGRect(x: 0, y: 0, width: width, height: height))
        save(preview.makeImage()!, to: directory.appendingPathComponent("preview-\(width).png"))
    }
    let iconURL = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
        .appendingPathComponent("google-play-icon.png")
    let icon = CGImageSourceCreateImageAtIndex(CGImageSourceCreateWithURL(iconURL as CFURL, nil)!, 0, nil)!
    let comparison = canvas(856, 298)
    comparison.setFillColor(color(0xEDF2F5))
    comparison.fill(CGRect(x: 0, y: 0, width: 856, height: 298))
    comparison.interpolationQuality = .high
    comparison.draw(icon, in: CGRect(x: 24, y: 24, width: 250, height: 250))
    comparison.draw(image, in: CGRect(x: 306, y: 24, width: 512, height: 250))
    save(comparison.makeImage()!, to: directory.appendingPathComponent("icon-comparison.png"))
}
