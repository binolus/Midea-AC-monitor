package midea

import (
	"crypto/aes"
	"crypto/cipher"
	"crypto/md5"
	"crypto/rand"
	"crypto/sha256"
	"encoding/binary"
	"encoding/hex"
	"errors"
	"fmt"
	"io"
	"math"
	"net"
	"strconv"
	"sync"
	"time"
)

var (
	signKey = []byte("xhdiwjnchekd4d512chdjx5d8e4c394D2D7S")
	encKey  = func() []byte {
		h := md5.Sum(signKey)
		return h[:]
	}()
)

var crc8Table = [256]byte{
	0x00, 0x5E, 0xBC, 0xE2, 0x61, 0x3F, 0xDD, 0x83,
	0xC2, 0x9C, 0x7E, 0x20, 0xA3, 0xFD, 0x1F, 0x41,
	0x9D, 0xC3, 0x21, 0x7F, 0xFC, 0xA2, 0x40, 0x1E,
	0x5F, 0x01, 0xE3, 0xBD, 0x3E, 0x60, 0x82, 0xDC,
	0x23, 0x7D, 0x9F, 0xC1, 0x42, 0x1C, 0xFE, 0xA0,
	0xE1, 0xBF, 0x5D, 0x03, 0x80, 0xDE, 0x3C, 0x62,
	0xBE, 0xE0, 0x02, 0x5C, 0xDF, 0x81, 0x63, 0x3D,
	0x7C, 0x22, 0xC0, 0x9E, 0x1D, 0x43, 0xA1, 0xFF,
	0x46, 0x18, 0xFA, 0xA4, 0x27, 0x79, 0x9B, 0xC5,
	0x84, 0xDA, 0x38, 0x66, 0xE5, 0xBB, 0x59, 0x07,
	0xDB, 0x85, 0x67, 0x39, 0xBA, 0xE4, 0x06, 0x58,
	0x19, 0x47, 0xA5, 0xFB, 0x78, 0x26, 0xC4, 0x9A,
	0x65, 0x3B, 0xD9, 0x87, 0x04, 0x5A, 0xB8, 0xE6,
	0xA7, 0xF9, 0x1B, 0x45, 0xC6, 0x98, 0x7A, 0x24,
	0xF8, 0xA6, 0x44, 0x1A, 0x99, 0xC7, 0x25, 0x7B,
	0x3A, 0x64, 0x86, 0xD8, 0x5B, 0x05, 0xE7, 0xB9,
	0x8C, 0xD2, 0x30, 0x6E, 0xED, 0xB3, 0x51, 0x0F,
	0x4E, 0x10, 0xF2, 0xAC, 0x2F, 0x71, 0x93, 0xCD,
	0x11, 0x4F, 0xAD, 0xF3, 0x70, 0x2E, 0xCC, 0x92,
	0xD3, 0x8D, 0x6F, 0x31, 0xB2, 0xEC, 0x0E, 0x50,
	0xAF, 0xF1, 0x13, 0x4D, 0xCE, 0x90, 0x72, 0x2C,
	0x6D, 0x33, 0xD1, 0x8F, 0x0C, 0x52, 0xB0, 0xEE,
	0x32, 0x6C, 0x8E, 0xD0, 0x53, 0x0D, 0xEF, 0xB1,
	0xF0, 0xAE, 0x4C, 0x12, 0x91, 0xCF, 0x2D, 0x73,
	0xCA, 0x94, 0x76, 0x28, 0xAB, 0xF5, 0x17, 0x49,
	0x08, 0x56, 0xB4, 0xEA, 0x69, 0x37, 0xD5, 0x8B,
	0x57, 0x09, 0xEB, 0xB5, 0x36, 0x68, 0x8A, 0xD4,
	0x95, 0xCB, 0x29, 0x77, 0xF4, 0xAA, 0x48, 0x16,
	0xE9, 0xB7, 0x55, 0x0B, 0x88, 0xD6, 0x34, 0x6A,
	0x2B, 0x75, 0x97, 0xC9, 0x4A, 0x14, 0xF6, 0xA8,
	0x74, 0x2A, 0xC8, 0x96, 0x15, 0x4B, 0xA9, 0xF7,
	0xB6, 0xE8, 0x0A, 0x54, 0xD7, 0x89, 0x6B, 0x35,
}

func crc8(data []byte) byte {
	var v byte
	for _, b := range data {
		v = crc8Table[v^b]
	}
	return v
}

func frameChecksum(data []byte) byte {
	var sum int
	for _, b := range data {
		sum += int(b)
	}
	return byte((^sum + 1) & 0xFF)
}

func aesCBCEncrypt(key, data []byte) ([]byte, error) {
	block, err := aes.NewCipher(key)
	if err != nil {
		return nil, err
	}
	iv := make([]byte, aes.BlockSize)
	out := make([]byte, len(data))
	cipher.NewCBCEncrypter(block, iv).CryptBlocks(out, data)
	return out, nil
}

func aesCBCDecrypt(key, data []byte) ([]byte, error) {
	if len(data)%aes.BlockSize != 0 {
		return nil, errors.New("aes-cbc payload not multiple of block size")
	}
	block, err := aes.NewCipher(key)
	if err != nil {
		return nil, err
	}
	iv := make([]byte, aes.BlockSize)
	out := make([]byte, len(data))
	cipher.NewCBCDecrypter(block, iv).CryptBlocks(out, data)
	return out, nil
}

func aesECBEncryptPKCS7(data []byte) ([]byte, error) {
	block, err := aes.NewCipher(encKey)
	if err != nil {
		return nil, err
	}
	padLen := aes.BlockSize - (len(data) % aes.BlockSize)
	padded := make([]byte, len(data)+padLen)
	copy(padded, data)
	for i := len(data); i < len(padded); i++ {
		padded[i] = byte(padLen)
	}
	out := make([]byte, len(padded))
	for i := 0; i < len(padded); i += aes.BlockSize {
		block.Encrypt(out[i:i+aes.BlockSize], padded[i:i+aes.BlockSize])
	}
	return out, nil
}

func aesECBDecryptPKCS7(data []byte) ([]byte, error) {
	if len(data) == 0 || len(data)%aes.BlockSize != 0 {
		return nil, errors.New("aes-ecb payload invalid length")
	}
	block, err := aes.NewCipher(encKey)
	if err != nil {
		return nil, err
	}
	out := make([]byte, len(data))
	for i := 0; i < len(data); i += aes.BlockSize {
		block.Decrypt(out[i:i+aes.BlockSize], data[i:i+aes.BlockSize])
	}
	padLen := int(out[len(out)-1])
	if padLen == 0 || padLen > aes.BlockSize || padLen > len(out) {
		return nil, errors.New("invalid pkcs7 padding")
	}
	for i := len(out) - padLen; i < len(out); i++ {
		if out[i] != byte(padLen) {
			return nil, errors.New("invalid pkcs7 padding bytes")
		}
	}
	return out[:len(out)-padLen], nil
}

func v2Sign(packet []byte) []byte {
	buf := make([]byte, len(packet)+len(signKey))
	copy(buf, packet)
	copy(buf[len(packet):], signKey)
	sum := md5.Sum(buf)
	return sum[:]
}

func encodeV2Packet(deviceID uint64, frame []byte) ([]byte, error) {
	encrypted, err := aesECBEncryptPKCS7(frame)
	if err != nil {
		return nil, err
	}
	totalLen := 40 + len(encrypted) + 16
	header := make([]byte, 40)
	header[0] = 0x5A
	header[1] = 0x5A
	header[2] = 0x01
	header[3] = 0x11
	binary.LittleEndian.PutUint16(header[4:6], uint16(totalLen))
	header[6] = 0x20
	header[7] = 0x00

	now := time.Now().UTC()
	header[12] = byte(now.Nanosecond() / 10000000)
	header[13] = byte(now.Second())
	header[14] = byte(now.Minute())
	header[15] = byte(now.Hour())
	header[16] = byte(now.Day())
	header[17] = byte(now.Month())
	header[18] = byte(now.Year() % 100)
	header[19] = byte(now.Year() / 100)

	binary.LittleEndian.PutUint64(header[20:28], deviceID)

	pkt := make([]byte, 0, totalLen)
	pkt = append(pkt, header...)
	pkt = append(pkt, encrypted...)
	pkt = append(pkt, v2Sign(pkt)...)
	return pkt, nil
}

func decodeV2Packet(data []byte) ([]byte, error) {
	if len(data) < 56 {
		return nil, fmt.Errorf("v2 packet too short: %d", len(data))
	}
	if data[0] != 0x5A || data[1] != 0x5A {
		return nil, fmt.Errorf("invalid v2 magic: %x", data[:2])
	}
	length := int(binary.LittleEndian.Uint16(data[4:6]))
	if length < 56 || len(data) < length {
		return nil, fmt.Errorf("truncated v2 packet: have %d need %d", len(data), length)
	}
	pkt := data[:length]
	expectedSig := v2Sign(pkt[:length-16])
	gotSig := pkt[length-16:]
	for i := 0; i < 16; i++ {
		if expectedSig[i] != gotSig[i] {
			return nil, errors.New("v2 md5 signature mismatch")
		}
	}
	return aesECBDecryptPKCS7(pkt[40 : length-16])
}

func buildACFrame(frameType byte, payload []byte, msgID byte) []byte {
	body := make([]byte, len(payload)+2)
	copy(body, payload)
	body[len(payload)] = msgID
	body[len(payload)+1] = crc8(body[:len(payload)+1])

	header := make([]byte, 10)
	header[0] = 0xAA
	header[1] = byte(len(body) + 10)
	header[2] = 0xAC // Air Conditioner
	header[8] = 0x00
	header[9] = frameType

	frame := make([]byte, 0, len(header)+len(body)+1)
	frame = append(frame, header...)
	frame = append(frame, body...)
	frame = append(frame, frameChecksum(frame[1:]))
	return frame
}

func decodeBCD(b byte) int {
	return 10*int(b>>4) + int(b&0x0F)
}

// ACState holds complete parsed telemetry and control state.
type ACState struct {
	Power            bool    `json:"power"`
	TargetTemp       float64 `json:"target_temp"`
	Mode             int     `json:"mode"`
	ModeName         string  `json:"mode_name"`
	FanSpeed         int     `json:"fan_speed"`
	FanName          string  `json:"fan_name"`
	SwingMode        int     `json:"swing_mode"`
	SwingName        string  `json:"swing_name"`
	Eco              bool    `json:"eco"`
	Turbo            bool    `json:"turbo"`
	Sleep            bool    `json:"sleep"`
	DisplayOn        bool    `json:"display_on"`
	Fahrenheit       bool    `json:"fahrenheit"`
	FollowMe         bool    `json:"follow_me"`
	Purifier         bool    `json:"purifier"`
	FreezeProtection bool    `json:"freeze_protection"`
	FilterAlert      bool    `json:"filter_alert"`
	TargetHumidity   int     `json:"target_humidity"`
	ErrorCode        int     `json:"error_code"`

	IndoorTemp      float64 `json:"indoor_temp"`
	OutdoorTemp     float64 `json:"outdoor_temp"`
	IndoorCoilTemp  float64 `json:"indoor_coil_temp"`
	OutdoorCoilTemp float64 `json:"outdoor_coil_temp"`

	CompressorFreq       int `json:"compressor_freq"`
	TargetCompressorFreq int `json:"target_compressor_freq"`
	IndoorFanRPM         int `json:"indoor_fan_rpm"`
	TargetIndoorFanRPM   int `json:"target_indoor_fan_rpm"`

	TotalEnergyKWh   float64 `json:"total_energy_kwh"`
	CurrentEnergyKWh float64 `json:"current_energy_kwh"`
	ReportedPowerW   float64 `json:"reported_power_w"`
}

// ControlRequest allows partial updates to AC settings.
type ControlRequest struct {
	Power      *bool    `json:"power,omitempty"`
	TargetTemp *float64 `json:"target_temp,omitempty"`
	Mode       *int     `json:"mode,omitempty"`
	FanSpeed   *int     `json:"fan_speed,omitempty"`
	SwingMode  *int     `json:"swing_mode,omitempty"`
	Eco        *bool    `json:"eco,omitempty"`
	Turbo      *bool    `json:"turbo,omitempty"`
	Sleep      *bool    `json:"sleep,omitempty"`
	FollowMe   *bool    `json:"follow_me,omitempty"`
	BeepOn     *bool    `json:"beep_on,omitempty"`
}

func ModeName(m int) string {
	switch m {
	case 1:
		return "Auto"
	case 2:
		return "Cool"
	case 3:
		return "Dry"
	case 4:
		return "Heat"
	case 5:
		return "Fan"
	default:
		return fmt.Sprintf("Mode %d", m)
	}
}

func FanName(f int) string {
	switch {
	case f == 102:
		return "Auto"
	case f <= 40:
		return "Low"
	case f <= 60:
		return "Med"
	default:
		return "High"
	}
}

func SwingName(s int) string {
	switch s {
	case 0:
		return "Off"
	case 3:
		return "Horizontal"
	case 12:
		return "Vertical"
	case 15:
		return "Both"
	default:
		return fmt.Sprintf("Swing %d", s)
	}
}

// Client manages an authenticated Midea V3 LAN TCP connection.
type Client struct {
	mu       sync.Mutex
	ip       string
	port     int
	deviceID uint64
	token    []byte
	key      []byte

	conn       net.Conn
	localKey   []byte
	authExpiry time.Time
	packetID   uint16
	msgID      byte
	rxBuf      []byte
}

func NewClient(ip string, port int, deviceID uint64, tokenHex, keyHex string) (*Client, error) {
	token, err := hex.DecodeString(tokenHex)
	if err != nil {
		return nil, fmt.Errorf("invalid token hex: %w", err)
	}
	key, err := hex.DecodeString(keyHex)
	if err != nil {
		return nil, fmt.Errorf("invalid key hex: %w", err)
	}
	return &Client{
		ip:       ip,
		port:     port,
		deviceID: deviceID,
		token:    token,
		key:      key,
	}, nil
}

func (c *Client) closeLocked() {
	if c.conn != nil {
		_ = c.conn.Close()
		c.conn = nil
	}
	c.localKey = nil
	c.rxBuf = nil
	c.packetID = 0
}

func (c *Client) ensureAuthLocked() error {
	if c.conn != nil && c.localKey != nil && time.Now().Before(c.authExpiry) {
		return nil
	}
	c.closeLocked()

	addr := net.JoinHostPort(c.ip, strconv.Itoa(c.port))
	conn, err := net.DialTimeout("tcp", addr, 5*time.Second)
	if err != nil {
		return fmt.Errorf("tcp connect %s: %w", addr, err)
	}
	c.conn = conn

	// Handshake request (packet type 0x0)
	pkt := make([]byte, 0, 8+len(c.token))
	pkt = append(pkt, 0x83, 0x70)
	lenBuf := make([]byte, 2)
	binary.BigEndian.PutUint16(lenBuf, uint16(len(c.token)))
	pkt = append(pkt, lenBuf...)
	pkt = append(pkt, 0x20, 0x00)
	pidBuf := make([]byte, 2)
	binary.BigEndian.PutUint16(pidBuf, c.packetID)
	pkt = append(pkt, pidBuf...)
	pkt = append(pkt, c.token...)
	c.packetID = (c.packetID + 1) & 0x0FFF

	_ = c.conn.SetWriteDeadline(time.Now().Add(4 * time.Second))
	if _, err := c.conn.Write(pkt); err != nil {
		c.closeLocked()
		return fmt.Errorf("handshake write: %w", err)
	}

	resp, err := c.readV3PacketLocked(4 * time.Second)
	if err != nil {
		c.closeLocked()
		return fmt.Errorf("handshake read: %w", err)
	}
	if len(resp) != 64 {
		c.closeLocked()
		return fmt.Errorf("handshake response invalid length: %d", len(resp))
	}

	encPart := resp[:32]
	rxHash := resp[32:64]
	decPart, err := aesCBCDecrypt(c.key, encPart)
	if err != nil {
		c.closeLocked()
		return fmt.Errorf("handshake decrypt: %w", err)
	}
	calcHash := sha256.Sum256(decPart)
	for i := 0; i < 32; i++ {
		if calcHash[i] != rxHash[i] {
			c.closeLocked()
			return errors.New("handshake sha256 mismatch")
		}
	}
	localKey := make([]byte, 32)
	for i := 0; i < 32; i++ {
		localKey[i] = decPart[i] ^ c.key[i]
	}
	c.localKey = localKey
	c.authExpiry = time.Now().Add(11 * time.Hour)

	// Brief settle after V3 handshake as required by dongle firmware
	time.Sleep(500 * time.Millisecond)
	return nil
}

func (c *Client) readV3PacketLocked(timeout time.Duration) ([]byte, error) {
	deadline := time.Now().Add(timeout)
	tmp := make([]byte, 1024)

	for {
		// Check if buffer already has a complete 0x8370 packet
		start := -1
		for i := 0; i+1 < len(c.rxBuf); i++ {
			if c.rxBuf[i] == 0x83 && c.rxBuf[i+1] == 0x70 {
				start = i
				break
			}
		}
		if start > 0 {
			c.rxBuf = c.rxBuf[start:]
		}
		if start >= 0 && len(c.rxBuf) >= 6 {
			totalSize := int(binary.BigEndian.Uint16(c.rxBuf[2:4])) + 8
			if len(c.rxBuf) >= totalSize {
				packet := make([]byte, totalSize)
				copy(packet, c.rxBuf[:totalSize])
				c.rxBuf = c.rxBuf[totalSize:]
				return c.decodeV3PacketLocked(packet)
			}
		}

		if time.Now().After(deadline) {
			return nil, errors.New("read timeout")
		}
		_ = c.conn.SetReadDeadline(deadline)
		n, err := c.conn.Read(tmp)
		if n > 0 {
			c.rxBuf = append(c.rxBuf, tmp[:n]...)
		}
		if err != nil {
			if errors.Is(err, io.EOF) {
				return nil, io.EOF
			}
			return nil, err
		}
	}
}

func (c *Client) decodeV3PacketLocked(packet []byte) ([]byte, error) {
	if len(packet) < 8 || packet[0] != 0x83 || packet[1] != 0x70 || packet[4] != 0x20 {
		return nil, errors.New("invalid v3 packet header")
	}
	pktType := packet[5] & 0x0F
	switch pktType {
	case 0x1: // HANDSHAKE_RESPONSE
		return packet[8:], nil
	case 0x3: // ENCRYPTED_RESPONSE
		if len(packet) < 6+32 || c.localKey == nil {
			return nil, errors.New("encrypted packet too short or unauthenticated")
		}
		header := packet[:6]
		encPayload := packet[6 : len(packet)-32]
		rxHash := packet[len(packet)-32:]
		decPayload, err := aesCBCDecrypt(c.localKey, encPayload)
		if err != nil {
			return nil, err
		}
		h := sha256.New()
		h.Write(header)
		h.Write(decPayload)
		calc := h.Sum(nil)
		for i := 0; i < 32; i++ {
			if calc[i] != rxHash[i] {
				return nil, errors.New("v3 sha256 mismatch")
			}
		}
		pad := int(header[5] >> 4)
		if len(decPayload) < 2+pad {
			return nil, errors.New("v3 payload too short for pad")
		}
		end := len(decPayload) - pad
		return decPayload[2:end], nil
	case 0xF:
		return nil, errors.New("device returned error packet")
	default:
		return nil, fmt.Errorf("unexpected v3 packet type 0x%x", pktType)
	}
}

func (c *Client) sendCommandLocked(frameType byte, payload []byte) ([]byte, error) {
	c.msgID++
	frame := buildACFrame(frameType, payload, c.msgID)
	v2Pkt, err := encodeV2Packet(c.deviceID, frame)
	if err != nil {
		return nil, err
	}

	var lastErr error
	for attempt := 0; attempt < 3; attempt++ {
		if err := c.ensureAuthLocked(); err != nil {
			lastErr = err
			continue
		}

		// Encode V3 encrypted request (type 0x6)
		rem := (len(v2Pkt) + 2) % 16
		pad := 0
		if rem != 0 {
			pad = 16 - rem
		}
		length := len(v2Pkt) + pad + 32
		header := []byte{
			0x83, 0x70,
			byte(length >> 8), byte(length & 0xFF),
			0x20,
			byte((pad << 4) | 0x06),
		}
		plain := make([]byte, 2+len(v2Pkt)+pad)
		binary.BigEndian.PutUint16(plain[0:2], c.packetID)
		copy(plain[2:], v2Pkt)
		if pad > 0 {
			_, _ = rand.Read(plain[2+len(v2Pkt):])
		}
		c.packetID = (c.packetID + 1) & 0x0FFF

		h := sha256.New()
		h.Write(header)
		h.Write(plain)
		hash := h.Sum(nil)

		enc, err := aesCBCEncrypt(c.localKey, plain)
		if err != nil {
			c.closeLocked()
			lastErr = err
			continue
		}

		wire := make([]byte, 0, len(header)+len(enc)+len(hash))
		wire = append(wire, header...)
		wire = append(wire, enc...)
		wire = append(wire, hash...)

		_ = c.conn.SetWriteDeadline(time.Now().Add(3 * time.Second))
		if _, err := c.conn.Write(wire); err != nil {
			c.closeLocked()
			lastErr = err
			continue
		}

		v2Resp, err := c.readV3PacketLocked(3 * time.Second)
		if err != nil {
			c.closeLocked()
			lastErr = err
			continue
		}
		acFrame, err := decodeV2Packet(v2Resp)
		if err != nil {
			c.closeLocked()
			lastErr = err
			continue
		}
		if len(acFrame) < 12 || acFrame[0] != 0xAA {
			lastErr = errors.New("invalid AC frame response")
			continue
		}
		// Strip 10-byte AA header and trailing checksum byte -> return payload (starting at 0xC0 / 0xC1)
		return acFrame[10 : len(acFrame)-1], nil
	}
	return nil, fmt.Errorf("command failed after retries: %w", lastErr)
}

func parseStateTemp(raw byte, dec float64, fahrenheit bool) float64 {
	if raw == 0xFF {
		return 0
	}
	t := (float64(raw) - 50.0) / 2.0
	if !fahrenheit && dec > 0 {
		base := math.Trunc(t)
		if t >= 0 {
			return base + dec
		}
		return base - dec
	}
	if dec >= 0.5 {
		base := math.Trunc(t)
		if t >= 0 {
			return base + 0.5
		}
		return base - 0.5
	}
	return t
}

func applyStateResponse(st *ACState, p []byte) {
	if len(p) < 17 || p[0] != 0xC0 {
		return
	}
	st.Power = (p[1] & 0x01) != 0
	st.TargetTemp = float64(p[2]&0x0F) + 16.0
	if (p[2] & 0x10) != 0 {
		st.TargetTemp += 0.5
	}
	st.Mode = int((p[2] >> 5) & 0x07)
	st.ModeName = ModeName(st.Mode)
	st.FanSpeed = int(p[3] & 0x7F)
	st.FanName = FanName(st.FanSpeed)
	st.SwingMode = int(p[7] & 0x0F)
	st.SwingName = SwingName(st.SwingMode)

	st.Turbo = (p[8]&0x20) != 0 || (p[10]&0x02) != 0
	st.FollowMe = (p[8] & 0x80) != 0
	st.Eco = (p[9] & 0x10) != 0
	st.Purifier = (p[9] & 0x20) != 0
	st.Sleep = (p[10] & 0x01) != 0
	st.Fahrenheit = (p[10] & 0x04) != 0

	inDec := float64(p[15]&0x0F) / 10.0
	outDec := float64(p[15]>>4) / 10.0
	if p[11] != 0xFF {
		st.IndoorTemp = parseStateTemp(p[11], inDec, st.Fahrenheit)
	}
	if p[12] != 0xFF {
		st.OutdoorTemp = parseStateTemp(p[12], outDec, st.Fahrenheit)
	}

	if alt := p[13] & 0x1F; alt != 0 {
		st.TargetTemp = float64(alt) + 12.0
		if (p[2] & 0x10) != 0 {
			st.TargetTemp += 0.5
		}
	}
	st.FilterAlert = (p[13] & 0x20) != 0
	st.DisplayOn = p[14] != 0x70
	st.ErrorCode = int(p[16])
	if len(p) >= 20 {
		st.TargetHumidity = int(p[19] & 0x7F)
	}
	if len(p) >= 22 {
		st.FreezeProtection = (p[21] & 0x80) != 0
	}
}

func applyGroup1Response(st *ACState, p []byte) {
	if len(p) < 15 || p[0] != 0xC1 || p[3] != 0x41 {
		return
	}
	st.CompressorFreq = int(p[4])
	st.TargetCompressorFreq = int(p[5])
	// T1/T2 use offset 30, T3/T4 use offset 50
	st.IndoorCoilTemp = (float64(p[11]) - 30.0) / 2.0
	st.OutdoorCoilTemp = (float64(p[12]) - 50.0) / 2.0
}

func applyGroup2Response(st *ACState, p []byte) {
	if len(p) < 9 || p[0] != 0xC1 || p[3] != 0x42 {
		return
	}
	st.TargetIndoorFanRPM = int(p[4]) * 8
	st.IndoorFanRPM = int(p[5]) * 8
}

func applyGroup4Response(st *ACState, p []byte) {
	if len(p) < 19 || p[0] != 0xC1 || p[3] != 0x44 {
		return
	}
	parseEnergyBCD := func(d []byte) float64 {
		return 10000.0*float64(decodeBCD(d[0])) +
			100.0*float64(decodeBCD(d[1])) +
			1.0*float64(decodeBCD(d[2])) +
			0.01*float64(decodeBCD(d[3]))
	}
	parsePowerBCD := func(d []byte) float64 {
		return 1000.0*float64(decodeBCD(d[0])) +
			10.0*float64(decodeBCD(d[1])) +
			0.1*float64(decodeBCD(d[2]))
	}
	total := parseEnergyBCD(p[4:8])
	curr := parseEnergyBCD(p[12:16])
	pwr := parsePowerBCD(p[16:19])
	if total > 0 || curr > 0 || pwr > 0 {
		st.TotalEnergyKWh = math.Round(total*100) / 100
		st.CurrentEnergyKWh = math.Round(curr*100) / 100
		st.ReportedPowerW = math.Round(pwr*10) / 10
	}
}

// PollAll queries basic state + Group 1 (compressor/coils) + Group 2 (fan RPM) + Group 4 (energy).
// Pass previous state so a single dropped Group 1/2/4 sub-query keeps last valid telemetry instead of zeroing it.
func (c *Client) PollAll(prev *ACState) (ACState, error) {
	c.mu.Lock()
	defer c.mu.Unlock()

	var st ACState
	if prev != nil {
		st = *prev
	}

	// 1. State query (retry once if an async non-0xC0 push frame was ahead in TCP stream)
	stateCmd := []byte{
		0x41, 0x81, 0x00, 0xFF, 0x03, 0xFF, 0x00, 0x02,
		0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
		0x00, 0x00, 0x00, 0x00, 0x03,
	}
	gotState := false
	var lastErr error
	for attempt := 0; attempt < 2; attempt++ {
		p, err := c.sendCommandLocked(0x03, stateCmd)
		if err != nil {
			lastErr = err
			break
		}
		if len(p) >= 17 && p[0] == 0xC0 {
			applyStateResponse(&st, p)
			gotState = true
			break
		}
	}
	if !gotState {
		if prev == nil || prev.TargetTemp < 16 {
			if lastErr != nil {
				return st, lastErr
			}
			return st, errors.New("non-0xC0 state frame received")
		}
		if lastErr != nil {
			return st, lastErr
		}
	}

	// 2. Group 1 (compressor Hz & coil temps)
	g1Cmd := make([]byte, 20)
	g1Cmd[0], g1Cmd[1], g1Cmd[2], g1Cmd[3] = 0x41, 0x21, 0x01, 0x41
	if p1, err := c.sendCommandLocked(0x03, g1Cmd); err == nil && len(p1) >= 15 && p1[0] == 0xC1 && p1[3] == 0x41 {
		applyGroup1Response(&st, p1)
	}

	// 3. Group 2 (indoor fan RPM)
	g2Cmd := make([]byte, 20)
	g2Cmd[0], g2Cmd[1], g2Cmd[2], g2Cmd[3] = 0x41, 0x21, 0x01, 0x42
	if p2, err := c.sendCommandLocked(0x03, g2Cmd); err == nil && len(p2) >= 9 && p2[0] == 0xC1 && p2[3] == 0x42 {
		applyGroup2Response(&st, p2)
	}

	// 4. Group 4 (energy BCD)
	g4Cmd := make([]byte, 20)
	g4Cmd[0], g4Cmd[1], g4Cmd[2], g4Cmd[3] = 0x41, 0x21, 0x01, 0x44
	if p4, err := c.sendCommandLocked(0x03, g4Cmd); err == nil && len(p4) >= 19 && p4[0] == 0xC1 && p4[3] == 0x44 {
		applyGroup4Response(&st, p4)
	}

	return st, nil
}

// ApplyControl merges partial ControlRequest onto current state and sends SetStateCommand.
func (c *Client) ApplyControl(cur ACState, req ControlRequest, defaultBeep bool) (ACState, error) {
	c.mu.Lock()
	defer c.mu.Unlock()

	next := cur
	if req.Power != nil {
		next.Power = *req.Power
	}
	if req.TargetTemp != nil {
		t := *req.TargetTemp
		if t < 16 {
			t = 16
		}
		if t > 30 {
			t = 30
		}
		next.TargetTemp = math.Round(t*2) / 2
	}
	if req.Mode != nil {
		next.Mode = *req.Mode
	}
	if req.FanSpeed != nil {
		next.FanSpeed = *req.FanSpeed
	}
	if req.SwingMode != nil {
		next.SwingMode = *req.SwingMode
	}
	if req.Eco != nil {
		next.Eco = *req.Eco
		if next.Eco {
			next.Turbo = false
		}
	}
	if req.Turbo != nil {
		next.Turbo = *req.Turbo
		if next.Turbo {
			next.Eco = false
		}
	}
	if req.Sleep != nil {
		next.Sleep = *req.Sleep
	}
	if req.FollowMe != nil {
		next.FollowMe = *req.FollowMe
	}
	beep := defaultBeep
	if req.BeepOn != nil {
		beep = *req.BeepOn
	}

	var beepByte, powerByte byte
	if beep {
		beepByte = 0x40
	}
	if next.Power {
		powerByte = 0x01
	}

	intTemp := int(math.Floor(next.TargetTemp))
	frac := next.TargetTemp - float64(intTemp)
	var tempByte, tempAltByte byte
	if intTemp >= 17 && intTemp <= 30 {
		tempByte = byte((intTemp - 16) & 0x0F)
	} else {
		tempAltByte = byte((intTemp - 12) & 0x1F)
	}
	if frac > 0 {
		tempByte |= 0x10
	}

	modeByte := byte((next.Mode & 0x07) << 5)
	swingByte := byte(0x30 | (next.SwingMode & 0x3F))

	var b8, b9, b10 byte
	if next.FollowMe {
		b8 |= 0x80
	}
	if next.Turbo {
		b8 |= 0x20
		b10 |= 0x02
	}
	if next.Eco {
		b9 |= 0x80
	}
	if next.Purifier {
		b9 |= 0x20
	}
	if next.Sleep {
		b10 |= 0x01
	}
	if next.Fahrenheit {
		b10 |= 0x04
	}
	var freezeByte byte
	if next.FreezeProtection {
		freezeByte = 0x80
	}

	cmd := []byte{
		0x40,
		0x02 | beepByte | powerByte,
		tempByte | modeByte,
		byte(next.FanSpeed),
		0x7F, 0x7F, 0x00,
		swingByte,
		b8,
		b9,
		b10,
		0x00, 0x00, 0x00, 0x00,
		0x00, 0x00, 0x00,
		tempAltByte,
		byte(next.TargetHumidity & 0x7F),
		0x00,
		freezeByte,
		0x00,
		0x00,
	}

	p, err := c.sendCommandLocked(0x02, cmd)
	if err != nil {
		return next, err
	}
	applyStateResponse(&next, p)
	return next, nil
}

// ToggleDisplay toggles the LED display on the indoor unit.
func (c *Client) ToggleDisplay(cur ACState, beep bool) (ACState, error) {
	c.mu.Lock()
	defer c.mu.Unlock()

	var beepByte byte
	if beep {
		beepByte = 0x40
	}
	cmd := []byte{
		0x41,
		0x02 | beepByte,
		0x00, 0xFF, 0x02,
		0x00, 0x02, 0x00, 0x00,
		0x00, 0x00, 0x00, 0x00,
		0x00, 0x00, 0x00, 0x00,
		0x00, 0x00, 0x00, 0x00,
	}
	p, err := c.sendCommandLocked(0x03, cmd)
	if err != nil {
		return cur, err
	}
	next := cur
	applyStateResponse(&next, p)
	return next, nil
}

// SendFollowMe injects an external room temperature (in Celsius) via Midea Follow-Me command (silent).
func (c *Client) SendFollowMe(cur ACState, temp float64) (ACState, error) {
	c.mu.Lock()
	defer c.mu.Unlock()

	if temp < 0 {
		temp = 0
	}
	if temp > 50 {
		temp = 50
	}
	rounded := math.Round(temp*2) / 2
	encoded := byte(int(rounded*2+50) & 0xFF)

	cmd := []byte{
		0x41, 0x23, 0x00, 0xFF, 0x01, encoded,
		0x00, 0x00, 0x00, 0x00, 0x00,
	}
	p, err := c.sendCommandLocked(0x03, cmd)
	if err != nil {
		return cur, err
	}
	next := cur
	applyStateResponse(&next, p)
	return next, nil
}
