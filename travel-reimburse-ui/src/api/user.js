// 用户相关接口
import request from '@/utils/request'

export function login(data) {
  return request({
    url: '/tenant-user-service/user/login',
    method: 'post',
    data: {
      username: data.phone || data.username,
      password: data.password
    }
  })
}

export function logout() {
  return request({
    url: '/tenant-user-service/user/logout',
    method: 'post'
  })
}

export function getUserInfo() {
  return request({
    url: '/tenant-user-service/user/info',
    method: 'get'
  })
}

export function sendCode(phone) {
  return request({
    url: '/tenant-user-service/user/sendCode',
    method: 'post',
    params: { phone }
  })
}

export function resetPassword(data) {
  return request({
    url: '/tenant-user-service/user/resetPassword',
    method: 'post',
    data
  })
}

export function changePassword(data) {
  return request({
    url: '/tenant-user-service/user/changePassword',
    method: 'post',
    data
  })
}

export function updateProfile(data) {
  return request({
    url: '/tenant-user-service/user/updateProfile',
    method: 'post',
    data
  })
}
