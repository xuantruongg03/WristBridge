AppSettingsPage({
  build({ settingsStorage }) {
    return Section({}, [
      Text({}, ['Cheetah Round · Tuyến đường']),
      Text({}, ['Chọn tuyến trong WristBridge, sao chép mã từ mục Đồng hồ và dán vào đây. Mở lại WristBridge trên đồng hồ để nhận tuyến. Mã có chứa tọa độ.']),
      TextInput({
        label: 'Mã tuyến WB2 hoặc WB1',
        placeholder: 'WB2…',
        value: settingsStorage.getItem('track') || '',
        onChange: value => settingsStorage.setItem('track', String(value).trim())
      }),
      Button({ label: 'Xóa tuyến', onClick: () => settingsStorage.removeItem('track') })
    ])
  }
})
