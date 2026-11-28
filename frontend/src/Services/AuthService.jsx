import axios from "axios"

const registerUser = (data) => {
    return axios.post(`${import.meta.env.VITE_API_URL}/user/register`, data)
}
const loginUser = (data) => {
    return axios.post(`${import.meta.env.VITE_API_URL}/user/login`, data)
}
const AuthServices = { loginUser, registerUser }

export default AuthServices;