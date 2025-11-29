import AVFoundation
import React

@objc(VoiceFrequency)
class VoiceFrequencyModule: RCTEventEmitter {
  
  private var audioEngine: AVAudioEngine?
  private var inputNode: AVAudioInputNode?
  private var isListening = false
  private var startTime: Date?
  
  override init() {
    super.init()
  }
  
  @objc
  override static func requiresMainQueueSetup() -> Bool {
    return false
  }
  
  override func supportedEvents() -> [String]! {
    return ["VF_AUDIO_LEVEL"]
  }
  
  @objc
  func start(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
    guard !isListening else {
      reject("ALREADY_RECORDING", "Already recording", nil)
      return
    }
    
    // Check microphone permission
    AVAudioSession.sharedInstance().requestRecordPermission { granted in
      if !granted {
        reject("PERMISSION_DENIED", "Microphone permission not granted", nil)
        return
      }
      
      do {
        try self.startRecording()
        resolve(true)
      } catch {
        reject("START_ERROR", "Failed to start recording: \(error.localizedDescription)", error)
      }
    }
  }
  
  private func startRecording() throws {
    let audioSession = AVAudioSession.sharedInstance()
    try audioSession.setCategory(.record, mode: .measurement)
    try audioSession.setActive(true)
    
    audioEngine = AVAudioEngine()
    guard let audioEngine = audioEngine else { return }
    
    inputNode = audioEngine.inputNode
    guard let inputNode = inputNode else { return }
    
    let format = inputNode.outputFormat(forBus: 0)
    
    inputNode.installTap(onBus: 0, bufferSize: 1024, format: format) { buffer, _ in
      self.processAudioBuffer(buffer)
    }
    
    try audioEngine.start()
    isListening = true
    startTime = Date()
  }
  
  private func processAudioBuffer(_ buffer: AVAudioPCMBuffer) {
    guard let channelData = buffer.floatChannelData?[0] else { return }
    
    let frameLength = Int(buffer.frameLength)
    var sumSquares: Float = 0
    
    for i in 0..<frameLength {
      let sample = channelData[i]
      sumSquares += sample * sample
    }
    
    let rms = sqrt(sumSquares / Float(frameLength))
    let db = 20 * log10(rms)
    let normalizedLevel = max(0, min(1, (db + 60) / 60))
    
    let elapsedMs = Date().timeIntervalSince(startTime ?? Date()) * 1000
    let isVoiceDetected = normalizedLevel > 0.1
    
    let data: [String: Any] = [
      "level": normalizedLevel,
      "db": db,
      "elapsedMs": elapsedMs,
      "isVoiceDetected": isVoiceDetected,
      "frameCount": 0,
      "state": isListening ? "listening" : "idle"
    ]
    
    sendEvent(withName: "VF_AUDIO_LEVEL", body: data)
  }
  
  @objc
  func stop(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
    stopRecording()
    resolve(true)
  }
  
  private func stopRecording() {
    inputNode?.removeTap(onBus: 0)
    audioEngine?.stop()
    audioEngine = nil
    inputNode = nil
    isListening = false
    
    let data: [String: Any] = [
      "level": 0,
      "db": -100,
      "elapsedMs": 0,
      "isVoiceDetected": false,
      "frameCount": 0,
      "state": "idle"
    ]
    
    sendEvent(withName: "VF_AUDIO_LEVEL", body: data)
  }
  
  @objc
  func multiply(_ a: Double, b: Double, resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
    resolve(a * b)
  }
}