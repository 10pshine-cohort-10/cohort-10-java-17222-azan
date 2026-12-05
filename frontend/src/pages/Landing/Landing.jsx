import React from 'react'
import img1 from '../../assets/images/img1.png'
import { Link } from 'react-router-dom'

const Landing = () => {
    return (
        <>
            <div className="min-h-screen flex items-center justify-center px-8 py-4">
                <div className="max-w-4xl w-[80%] flex flex-col md:flex-row items-center justify-between gap-2">

                    {/* Left Side */}
                    <div className="space-y-4">
                        <h1 className="text-4xl font-bold text-gray-800">
                            Contact Management <br />
                            <span className="text-[#FF4500]">System.</span>
                        </h1>

                        <p className="text-gray-600 text-sm max-w-sm">
                            Save, search, and organize all your contacts easily in one place.
                        </p>

                        <div className="flex gap-3">
                            <Link
                                to="/register"
                                className="bg-[#FF4500] text-white px-5 py-2 rounded inline-block"
                            >
                                Register
                            </Link>

                            <Link
                                to="/login"
                                className="bg-blue-600 text-white px-5 py-2 rounded inline-block"
                            >
                                Login
                            </Link>
                        </div>
                    </div>




                    {/* Right Side Image/SVG */}
                    <img src={img1} alt="Contact Management" className="w-72 md:w-96" />

                </div>
            </div>
        </>
    )
}

export default Landing
